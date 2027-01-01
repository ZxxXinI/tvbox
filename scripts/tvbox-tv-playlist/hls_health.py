"""Bounded readability checks for HLS manifests; never read media segments."""

import collections
import concurrent.futures
import functools
import http.client
import ipaddress
import socket
import ssl
import time
from urllib.parse import urljoin, urlsplit, urlunsplit

WORKERS = 24
PER_HOST = 4
SOCKET_TIMEOUT = 4.0
MAX_MANIFEST = 65536
STANDARD_PORTS = {80, 443, 8080, 8443}
HLS_TYPES = {'application/vnd.apple.mpegurl', 'application/x-mpegurl', 'audio/mpegurl', 'audio/x-mpegurl'}
TEXT_TYPES = HLS_TYPES | {'text/plain', 'application/octet-stream', ''}
REDIRECTS = {301, 302, 303, 307, 308}
TLS = ssl.create_default_context()

class Denied(Exception): pass
class Budget(Exception): pass


def canonical(url):
    p = urlsplit(url)
    if (p.scheme not in ('https', 'http') or not p.hostname or p.username is not None or p.password is not None
            or any(ord(c) < 33 or ord(c) == 127 for c in url)):
        raise Denied('unsafe_url')
    port = p.port
    if port is None: port = 443 if p.scheme == 'https' else 80
    if port == 0: raise Denied('invalid_port')
    return p, port


def public_ip(value):
    addr = ipaddress.ip_address(value)
    if isinstance(addr, ipaddress.IPv6Address):
        if addr.ipv4_mapped: addr = addr.ipv4_mapped
        elif (addr.sixtofour or addr.teredo or addr in ipaddress.ip_network('64:ff9b::/96')
              or addr in ipaddress.ip_network('64:ff9b:1::/48')):
            return False
    return addr.is_global and not addr.is_multicast and not addr.is_reserved


@functools.lru_cache(maxsize=4000)
def dns(host):
    try:
        answers = socket.getaddrinfo(host, None, type=socket.SOCK_STREAM)
    except socket.gaierror as e:
        return (), e.errno
    return tuple(sorted({a[4][0] for a in answers}, key=lambda ip: (':' in ip, ip))), None


def resolve(host):
    ips, err = dns(host)
    if err is not None: raise socket.gaierror(err)
    if not ips or not all(public_ip(ip) for ip in ips):
        raise Denied('nonpublic_address')
    return ips


def fetch(method, url, until, allowed, body=False):
    for _ in range(4):
        p, port = canonical(url)
        host = p.hostname.encode('idna').decode('ascii').lower()
        if port not in STANDARD_PORTS and (host, port) not in allowed:
            raise Denied('unlisted_redirect_port')
        ip = resolve(host)[0]
        remaining = min(SOCKET_TIMEOUT, until - time.monotonic())
        if remaining <= 0: raise Budget()
        conn = (http.client.HTTPSConnection(host, port, timeout=remaining, context=TLS)
                if p.scheme == 'https' else http.client.HTTPConnection(host, port, timeout=remaining))
        conn._create_connection = lambda _addr, timeout, source: socket.create_connection((ip, port), timeout, source)
        try:
            path = urlunsplit(('', '', p.path or '/', p.query, ''))
            conn.request(method, path, headers={'User-Agent':'TVBox-Playlist-Health-Check/1.0',
                                                'Accept':'application/vnd.apple.mpegurl, */*',
                                                'Accept-Encoding':'identity', 'Connection':'close'})
            with conn.getresponse() as response:
                status = response.status
                location = response.getheader('Location')
                if status in REDIRECTS and location:
                    url = urljoin(url, location)
                    continue
                mime = response.getheader('Content-Type', '').split(';', 1)[0].strip().lower()
                content = b''
                if body and status == 200 and mime in TEXT_TYPES and response.getheader('Content-Encoding', 'identity').lower() == 'identity':
                    # Incremental read; stop at byte or wall-clock budget. No media segments are downloaded.
                    while len(content) < MAX_MANIFEST:
                        remaining = min(SOCKET_TIMEOUT, until - time.monotonic())
                        if remaining <= 0: raise Budget()
                        # HTTPResponse may own the only remaining reference to the socket after Connection: close.
                        if conn.sock is not None: conn.sock.settimeout(remaining)
                        chunk = response.read1(min(4096, MAX_MANIFEST - len(content)))
                        if not chunk: break
                        content += chunk
                        if len(content) >= 16 and not content.lstrip(b'\xef\xbb\xbf\r\n\t ').startswith(b'#EXTM3U'):
                            break
                return status, mime, content, url
        finally:
            conn.close()
    raise Denied('redirect_limit')


def from_code(status):
    if status in (404, 410): return 'not_found_' + str(status)
    if status in (401, 403, 451, 429): return 'access_' + str(status)
    if 500 <= status <= 599: return 'server_5xx'
    return 'other_http_' + str(status)


def is_hls(url): return urlsplit(url).path.lower().endswith(('.m3u8', '.m3u'))


def probe(url, allowed):
    until = time.monotonic() + 8
    try:
        if is_hls(url):
            status, mime, content, _ = fetch('GET', url, until, allowed, body=True)
        else:
            status, mime, _, final = fetch('HEAD', url, until, allowed)
            if status in (200, 206) and (mime in HLS_TYPES or is_hls(final)):
                status, mime, content, _ = fetch('GET', final, until, allowed, body=True)
            elif status in (405, 501):
                return 'head_not_supported'
            elif status in (200, 206):
                if mime in ('text/html', 'application/json'): return 'head_unexpected_type'
                if mime.startswith(('audio/', 'video/')) or mime in {'application/octet-stream','application/mp2t'}:
                    return 'media_headers_only'
                return 'head_unverified_type'
            else:
                # A HEAD-only failure is not a verified playback failure.
                return 'head_' + from_code(status)
        if status != 200: return 'hls_' + from_code(status)
        lines = content.decode('utf-8-sig', 'replace').strip().splitlines()
        if not lines or lines[0].strip() != '#EXTM3U': return 'hls_not_verified'
        if (any(s.startswith(('#EXTINF:', '#EXT-X-STREAM-INF:')) for s in lines[1:])
                and any(s.strip() and not s.lstrip().startswith('#') for s in lines[1:])):
            return 'hls_manifest_valid'
        return 'hls_not_verified'
    except Denied as e: return 'excluded_' + str(e)
    except socket.gaierror: return 'dns_error'
    except (TimeoutError, Budget): return 'timeout'
    except ssl.SSLError: return 'tls_error'
    except ConnectionRefusedError: return 'connection_refused'
    except (http.client.HTTPException, OSError, ValueError, UnicodeError): return 'inconclusive_transport'


def scan(urls, max_seconds, report_progress=None, probe_url=probe):
    """Check each unique URL once with FIFO per host and a bounded global deadline."""
    started = time.monotonic()
    deadline = started + max_seconds
    pending = collections.defaultdict(collections.deque)
    allowed = set()
    results = {}
    for u in sorted(set(urls)):
        try:
            parsed, port = canonical(u)
            host = parsed.hostname.encode('idna').decode('ascii').lower()
            pending[host].append(u)
            allowed.add((host, port))
        except Denied as e:
            results[u] = 'excluded_' + str(e)
        except (ValueError, UnicodeError):
            results[u] = 'excluded_malformed_url'

    rotation = collections.deque(pending)
    active = collections.Counter()
    next_report = started + 30
    with concurrent.futures.ThreadPoolExecutor(max_workers=WORKERS) as pool:
        work = {}
        while rotation or work:
            now = time.monotonic()
            if now >= deadline:
                raise TimeoutError('playlist scan deadline exceeded')
            for _ in range(len(rotation)):
                if len(work) >= WORKERS:
                    break
                host = rotation.popleft()
                queue = pending[host]
                if active[host] < PER_HOST:
                    u = queue.popleft()
                    active[host] += 1
                    work[pool.submit(probe_url, u, allowed)] = host, u
                if queue:
                    rotation.append(host)
            if work:
                done, _ = concurrent.futures.wait(work, timeout=min(2, deadline - now),
                                                   return_when=concurrent.futures.FIRST_COMPLETED)
                for future in done:
                    host, u = work.pop(future)
                    results[u] = future.result()
                    active[host] -= 1
            if report_progress is not None and now >= next_report:
                report_progress(len(results), round(now - started, 1))
                next_report = now + 30
    return results
