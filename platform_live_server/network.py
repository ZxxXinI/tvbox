"""Connection policy for the standalone live service."""

import socket
import time

from urllib3.util import Timeout, connection


def prefer_ipv4_connection(address, timeout=Timeout.DEFAULT_TIMEOUT, source_address=None, socket_options=None):
    """Try IPv4 first, with a bounded per-address wait and IPv6 fallback."""
    host, port = address
    if timeout is Timeout.DEFAULT_TIMEOUT:
        timeout = socket.getdefaulttimeout()
    started = time.monotonic()
    addresses = socket.getaddrinfo(host.strip("[]"), port, socket.AF_UNSPEC, socket.SOCK_STREAM)
    addresses.sort(key=lambda info: info[0] != socket.AF_INET)
    error = OSError("No stream addresses returned by DNS")
    for index, (family, kind, protocol, _, peer) in enumerate(addresses):
        remaining = None if timeout is None else timeout - (time.monotonic() - started)
        if remaining is not None and remaining <= 0:
            raise TimeoutError("Live upstream connect timeout") from error
        sock = None
        try:
            sock = socket.socket(family, kind, protocol)
            for option in socket_options or ():
                sock.setsockopt(*option)
            if remaining is not None and index < len(addresses) - 1:
                remaining = min(remaining / 2, 0.75)
            sock.settimeout(remaining)
            if source_address:
                sock.bind(source_address)
            sock.connect(peer)
            return sock
        except OSError as exc:
            error = exc
            if sock is not None:
                sock.close()
    raise error


def configure_ipv4_preference() -> None:
    # Applied only by the standalone server entry point.
    connection.create_connection = prefer_ipv4_connection
