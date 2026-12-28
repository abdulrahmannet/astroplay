"""Remote Gamepad wire protocol v1 (see PROTOCOL.md).

All binary messages are little-endian. Button bits and axis ranges are
identical to XInput/XUSB so the server can copy them straight into the
virtual Xbox 360 report with no translation (= no extra latency).
"""
from __future__ import annotations

import struct
from dataclasses import dataclass

PROTOCOL_VERSION = 1
DEFAULT_WS_PORT = 8765
DEFAULT_UDP_PORT = 8766

MSG_STATE = 0x01   # phone -> PC   (WebSocket binary OR UDP)
MSG_RUMBLE = 0x02  # PC -> phone   (WebSocket binary)
MSG_PING = 0x03    # phone -> PC   (WebSocket binary OR UDP)
MSG_PONG = 0x04    # PC -> phone


class Btn:
    DPAD_UP = 0x0001
    DPAD_DOWN = 0x0002
    DPAD_LEFT = 0x0004
    DPAD_RIGHT = 0x0008
    START = 0x0010
    BACK = 0x0020      # "Select" / View
    L3 = 0x0040        # left stick click
    R3 = 0x0080        # right stick click
    LB = 0x0100
    RB = 0x0200
    GUIDE = 0x0400     # Xbox / Home button
    A = 0x1000
    B = 0x2000
    X = 0x4000
    Y = 0x8000


VALID_BUTTON_MASK = (
    Btn.DPAD_UP | Btn.DPAD_DOWN | Btn.DPAD_LEFT | Btn.DPAD_RIGHT | Btn.START
    | Btn.BACK | Btn.L3 | Btn.R3 | Btn.LB | Btn.RB | Btn.GUIDE
    | Btn.A | Btn.B | Btn.X | Btn.Y
)

# type, flags, seq, session, buttons, LT, RT, LX, LY, RX, RY  -> 20 bytes
_STATE = struct.Struct("<BBHIHBBhhhh")
_RUMBLE = struct.Struct("<BBB")      # type, large motor, small motor
_PING = struct.Struct("<BIQ")        # type, session, client timestamp (opaque u64)
STATE_SIZE = _STATE.size
assert STATE_SIZE == 20


@dataclass(slots=True)
class PadState:
    seq: int
    session: int
    buttons: int = 0
    lt: int = 0            # 0..255
    rt: int = 0            # 0..255
    lx: int = 0            # -32768..32767, right = +
    ly: int = 0            # -32768..32767, UP = +  (XInput convention)
    rx: int = 0
    ry: int = 0
    flags: int = 0         # reserved, must be 0


def pack_state(s: PadState) -> bytes:
    return _STATE.pack(MSG_STATE, s.flags, s.seq & 0xFFFF, s.session, s.buttons,
                       s.lt, s.rt, s.lx, s.ly, s.rx, s.ry)


def parse_state(data: bytes) -> PadState | None:
    if len(data) != STATE_SIZE or data[0] != MSG_STATE:
        return None
    _, flags, seq, session, buttons, lt, rt, lx, ly, rx, ry = _STATE.unpack(data)
    return PadState(seq, session, buttons & VALID_BUTTON_MASK, lt, rt, lx, ly, rx, ry, flags)


def pack_rumble(large: int, small: int) -> bytes:
    return _RUMBLE.pack(MSG_RUMBLE, large & 0xFF, small & 0xFF)


def pack_ping(session: int, ts: int) -> bytes:
    return _PING.pack(MSG_PING, session, ts)


def pack_pong(session: int, ts: int) -> bytes:
    return _PING.pack(MSG_PONG, session, ts)


def parse_ping(data: bytes) -> tuple[int, int] | None:
    """Returns (session, ts) for a PING or PONG packet."""
    if len(data) != _PING.size or data[0] not in (MSG_PING, MSG_PONG):
        return None
    _, session, ts = _PING.unpack(data)
    return session, ts


def seq_newer(new: int, old: int) -> bool:
    """True if 16-bit `new` is ahead of `old` (wrap-around safe). Drops stale UDP packets."""
    d = (new - old) & 0xFFFF
    return 0 < d < 0x8000
