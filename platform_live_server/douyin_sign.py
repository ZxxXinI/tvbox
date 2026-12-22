"""抖音网页版 a_bogus 纯 Python 签名实现（由 douyin_sign.js 逐行等价移植，零外部依赖）。"""

from __future__ import annotations

import math
import random
import time
from typing import Callable, Sequence

_MASK32 = 0xFFFFFFFF

_BASE64_TABLES = {
    "s0": "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=",
    "s1": "Dkdpgh4ZKsQB80/Mfvw36XI1R25+WUAlEi7NLboqYTOPuzmFjJnryx9HVGcaStCe=",
    "s2": "Dkdpgh4ZKsQB80/Mfvw36XI1R25-WUAlEi7NLboqYTOPuzmFjJnryx9HVGcaStCe=",
    "s3": "ckdp1h4ZKsUB80/Mfvw36XIgR25+WQAlEi7NLboqYTOPuzmFjJnryx9HVGDaStCe",
    "s4": "Dkdpgh2ZmsQB80/MfvV36XI1R45-WUAlEixNLwoqYTOPuzKFjJnry79HbGcaStCe",
}

_WINDOW_ENV_STR = "1536|747|1536|834|0|30|0|0|1536|834|1536|864|1525|747|24|24|Win32"


def _rotl32(value: int, shift: int) -> int:
    value &= _MASK32
    shift %= 32
    if shift == 0:
        return value
    return ((value << shift) | (value >> (32 - shift))) & _MASK32


def _rc4_encrypt(plaintext: str, key: str) -> str:
    s = list(range(256))
    j = 0
    key_len = len(key)
    for i in range(256):
        j = (j + s[i] + ord(key[i % key_len])) % 256
        s[i], s[j] = s[j], s[i]

    i = 0
    j = 0
    out: list[str] = []
    for ch in plaintext:
        i = (i + 1) % 256
        j = (j + s[i]) % 256
        s[i], s[j] = s[j], s[i]
        t = (s[i] + s[j]) % 256
        out.append(chr(s[t] ^ ord(ch)))
    return "".join(out)


class _SM3:
    def __init__(self) -> None:
        self.reg: list[int] = [0] * 8
        self.chunk: list[int] = []
        self.size: int = 0
        self.reset()

    def reset(self) -> None:
        self.reg = [
            1937774191,
            1226093241,
            388252375,
            3666478592,
            2842636476,
            372324522,
            3817729613,
            2969243214,
        ]
        self.chunk = []
        self.size = 0

    def write(self, data: str | Sequence[int]) -> None:
        raw = list(data.encode("utf-8")) if isinstance(data, str) else list(data)
        self.size += len(raw)
        need = 64 - len(self.chunk)
        if len(raw) < need:
            self.chunk.extend(raw)
            return
        self.chunk.extend(raw[:need])
        offset = need
        while len(self.chunk) >= 64:
            self._compress(self.chunk)
            if offset < len(raw):
                self.chunk = raw[offset : min(offset + 64, len(raw))]
            else:
                self.chunk = []
            offset += 64

    def _fill(self) -> None:
        bit_len = 8 * self.size
        self.chunk.append(128)
        f = len(self.chunk) % 64
        if 64 - f < 8:
            f -= 64
        while f < 56:
            self.chunk.append(0)
            f += 1
        high = bit_len // 4294967296
        for i in range(4):
            self.chunk.append((high >> (8 * (3 - i))) & 0xFF)
        for i in range(4):
            self.chunk.append((bit_len >> (8 * (3 - i))) & 0xFF)

    def _compress(self, block: Sequence[int]) -> None:
        w = [0] * 132
        for t in range(16):
            w[t] = (
                (block[4 * t] << 24)
                | (block[4 * t + 1] << 16)
                | (block[4 * t + 2] << 8)
                | block[4 * t + 3]
            ) & _MASK32
        for n in range(16, 68):
            a = w[n - 16] ^ w[n - 9] ^ _rotl32(w[n - 3], 15)
            a = a ^ _rotl32(a, 15) ^ _rotl32(a, 23)
            w[n] = (a ^ _rotl32(w[n - 13], 7) ^ w[n - 6]) & _MASK32
        for n in range(64):
            w[n + 68] = (w[n] ^ w[n + 4]) & _MASK32

        v = self.reg[:]
        for c in range(64):
            tj = 2043430169 if c < 16 else 2055708042
            ss1 = _rotl32((_rotl32(v[0], 12) + v[4] + _rotl32(tj, c)) & _MASK32, 7)
            ss2 = (ss1 ^ _rotl32(v[0], 12)) & _MASK32
            if c < 16:
                ff = (v[0] ^ v[1] ^ v[2]) & _MASK32
                gg = (v[4] ^ v[5] ^ v[6]) & _MASK32
            else:
                ff = ((v[0] & v[1]) | (v[0] & v[2]) | (v[1] & v[2])) & _MASK32
                gg = ((v[4] & v[5]) | ((~v[4] & _MASK32) & v[6])) & _MASK32
            tt1 = (ff + v[3] + ss2 + w[c + 68]) & _MASK32
            tt2 = (gg + v[7] + ss1 + w[c]) & _MASK32
            v[3] = v[2]
            v[2] = _rotl32(v[1], 9)
            v[1] = v[0]
            v[0] = tt1
            v[7] = v[6]
            v[6] = _rotl32(v[5], 19)
            v[5] = v[4]
            v[4] = (tt2 ^ _rotl32(tt2, 9) ^ _rotl32(tt2, 17)) & _MASK32

        for idx in range(8):
            self.reg[idx] = (self.reg[idx] ^ v[idx]) & _MASK32

    def sum(self, data: str | Sequence[int] | None = None) -> list[int]:
        if data:
            self.reset()
            self.write(data)
        self._fill()
        for f in range(0, len(self.chunk), 64):
            self._compress(self.chunk[f : f + 64])
        out = [0] * 32
        for f in range(8):
            c = self.reg[f]
            out[4 * f + 3] = c & 0xFF
            c >>= 8
            out[4 * f + 2] = c & 0xFF
            c >>= 8
            out[4 * f + 1] = c & 0xFF
            c >>= 8
            out[4 * f] = c & 0xFF
        self.reset()
        return out


def _get_long_int(round_idx: int, long_str: str) -> int:
    base = round_idx * 3
    length = len(long_str)
    b0 = ord(long_str[base]) if base < length else 0
    b1 = ord(long_str[base + 1]) if base + 1 < length else 0
    b2 = ord(long_str[base + 2]) if base + 2 < length else 0
    return (b0 << 16) | (b1 << 8) | b2


def _result_encrypt(long_str: str, table_key: str) -> str:
    table = _BASE64_TABLES[table_key]
    total = math.ceil(len(long_str) / 3 * 4)
    lound = 0
    long_int = _get_long_int(0, long_str)
    result: list[str] = []
    for i in range(total):
        cur_round = i // 4
        if cur_round != lound:
            lound = cur_round
            long_int = _get_long_int(lound, long_str)
        rem = i % 4
        if rem == 0:
            idx = (long_int & 16515072) >> 18
        elif rem == 1:
            idx = (long_int & 258048) >> 12
        elif rem == 2:
            idx = (long_int & 4032) >> 6
        else:
            idx = long_int & 63
        result.append(table[idx])
    return "".join(result)


def _gener_random(rand_val: float, option: tuple[int, int]) -> list[int]:
    r = int(rand_val)
    return [
        (r & 255 & 170) | (option[0] & 85),
        (r & 255 & 85) | (option[0] & 170),
        ((r >> 8) & 255 & 170) | (option[1] & 85),
        ((r >> 8) & 255 & 85) | (option[1] & 170),
    ]


def _generate_rc4_bb_str(
    url_search_params: str,
    user_agent: str,
    window_env_str: str,
    suffix: str = "cus",
    arguments: tuple[int, int, int] = (0, 1, 14),
    now_ms: Callable[[], int] | None = None,
) -> str:
    clock = now_ms or (lambda: int(time.time() * 1000))
    sm3 = _SM3()
    start_time = clock()
    url_search_params_list = sm3.sum(sm3.sum(url_search_params + suffix))
    cus = sm3.sum(sm3.sum(suffix))
    ua = sm3.sum(_result_encrypt(_rc4_encrypt(user_agent, "\x00\x01\x0e"), "s3"))
    end_time = clock()

    aid = 6383
    page_id = 6241
    b18 = 44
    b8 = 3

    b20 = (start_time >> 24) & 255
    b21 = (start_time >> 16) & 255
    b22 = (start_time >> 8) & 255
    b23 = start_time & 255
    b24 = int(start_time // (256**4)) & _MASK32
    b25 = int(start_time // (256**5)) & _MASK32

    b26 = (arguments[0] >> 24) & 255
    b27 = (arguments[0] >> 16) & 255
    b28 = (arguments[0] >> 8) & 255
    b29 = arguments[0] & 255

    b30 = (arguments[1] // 256) & 255
    b31 = (arguments[1] % 256) & 255
    b32 = (arguments[1] >> 24) & 255
    b33 = (arguments[1] >> 16) & 255

    b34 = (arguments[2] >> 24) & 255
    b35 = (arguments[2] >> 16) & 255
    b36 = (arguments[2] >> 8) & 255
    b37 = arguments[2] & 255

    b38 = url_search_params_list[21]
    b39 = url_search_params_list[22]
    b40 = cus[21]
    b41 = cus[22]
    b42 = ua[23]
    b43 = ua[24]

    b44 = (end_time >> 24) & 255
    b45 = (end_time >> 16) & 255
    b46 = (end_time >> 8) & 255
    b47 = end_time & 255
    b48 = b8
    b49 = int(end_time // (256**4)) & _MASK32
    b50 = int(end_time // (256**5)) & _MASK32

    b52 = (page_id >> 24) & 255
    b53 = (page_id >> 16) & 255
    b54 = (page_id >> 8) & 255
    b55 = page_id & 255

    b57 = aid & 255
    b58 = (aid >> 8) & 255
    b59 = (aid >> 16) & 255
    b60 = (aid >> 24) & 255

    window_env_list = [ord(ch) for ch in window_env_str]
    b64 = len(window_env_list)
    b65 = b64 & 255
    b66 = (b64 >> 8) & 255
    b70 = 0
    b71 = 0

    b72 = (
        b18 ^ b20 ^ b26 ^ b30 ^ b38 ^ b40 ^ b42 ^ b21 ^ b27 ^ b31 ^ b35 ^ b39 ^ b41 ^ b43 ^ b22
        ^ b28 ^ b32 ^ b36 ^ b23 ^ b29 ^ b33 ^ b37 ^ b44 ^ b45 ^ b46 ^ b47 ^ b48 ^ b49 ^ b50 ^ b24
        ^ b25 ^ b52 ^ b53 ^ b54 ^ b55 ^ b57 ^ b58 ^ b59 ^ b60 ^ b65 ^ b66 ^ b70 ^ b71
    )

    bb = [
        b18, b20, b52, b26, b30, b34, b58, b38, b40, b53, b42, b21, b27, b54, b55, b31,
        b35, b57, b39, b41, b43, b22, b28, b32, b60, b36, b23, b29, b33, b37, b44, b45,
        b59, b46, b47, b48, b49, b50, b24, b25, b65, b66, b70, b71,
        *window_env_list,
        b72,
    ]
    return _rc4_encrypt("".join(chr(x) for x in bb), chr(121))


def get_a_bogus(
    params: str,
    user_agent: str,
    *,
    rand_fn: Callable[[], float] | None = None,
    now_ms: Callable[[], int] | None = None,
) -> str:
    """计算抖音网页版接口所需的 a_bogus 签名参数。"""
    rng = rand_fn or random.random
    random_bytes = (
        _gener_random(rng() * 10000, (3, 45))
        + _gener_random(rng() * 10000, (1, 0))
        + _gener_random(rng() * 10000, (1, 5))
    )
    random_str = "".join(chr(x) for x in random_bytes)
    rc4_bb = _generate_rc4_bb_str(params, user_agent, _WINDOW_ENV_STR, now_ms=now_ms)
    return _result_encrypt(random_str + rc4_bb, "s4") + "="
