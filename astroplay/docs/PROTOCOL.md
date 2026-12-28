# AstroPlay protocol v1

Ports: WebSocket **8765/tcp** (handshake, rumble, ping, input; the only path over USB), UDP **8766/udp** (input + ping, Wi-Fi).

## Pairing QR / link
`astroplay://<ip>:<ws_port>?k=<code>&u=<udp_port>&n=<pc name>` (the app stores ip/code; USB mode reuses the code and connects to 127.0.0.1 through `adb reverse`).

## Handshake (WebSocket, text/JSON)
1. Phone -> `{"t":"hello","v":1,"token":"<k>","name":"Pixel 7"}` (within 5 s)
2. PC -> `{"t":"welcome","v":1,"session":<u32>,"udp":8766,"pad":1}`  
   Errors: close codes 4000 bad hello, 4001 bad token, 4002 version, 4003 full, 4004 pad/driver error.
3. Phone -> `{"t":"bye"}` on exit (optional).
4. Phone -> `{"t":"stats","rtt":4.2}` every ~2 s (round-trip ms, shown in the PC UI).

Close code 4010 = disconnected from the PC UI (the phone does not auto-reconnect).

## STATE packet (phone -> PC, 20 bytes, little-endian, WS binary or UDP)
| off | type | field |
|---|---|---|
| 0 | u8 | type = 0x01 |
| 1 | u8 | flags (0) |
| 2 | u16 | seq (wraps; PC drops stale) |
| 4 | u32 | session id from welcome |
| 8 | u16 | buttons (XUSB bits below) |
| 10 | u8 | LT 0..255 |
| 11 | u8 | RT 0..255 |
| 12 | i16 | LX (right = +) |
| 14 | i16 | LY (**up = +**) |
| 16 | i16 | RX |
| 18 | i16 | RY (**up = +**) |

Buttons: DUp 0x0001, DDown 0x0002, DLeft 0x0004, DRight 0x0008, Start 0x0010, Back 0x0020, L3 0x0040, R3 0x0080, LB 0x0100, RB 0x0200, Guide 0x0400, A 0x1000, B 0x2000, X 0x4000, Y 0x8000.

**Client rules:** send on every change AND repeat the current state at >= 30 Hz (60-120 Hz while sticks/gyro are active). The PC releases everything after 500 ms of silence, so a lost UDP "release" packet can never leave a button stuck. If UDP gets no PONG within ~1 s, fall back to WebSocket input.

## Other packets
- RUMBLE (PC -> phone, WS binary, 3 B): `0x02, large_motor u8, small_motor u8`
- PING (phone -> PC, 13 B, WS or UDP): `0x03, session u32, timestamp u64` -> PONG `0x04` same payload.
