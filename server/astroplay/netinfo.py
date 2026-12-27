"""LAN address discovery, pairing URI, QR matrix."""
from __future__ import annotations

import socket
from urllib.parse import quote

_VIRTUAL = ("vethernet", "virtualbox", "vmware", "hyper-v", "wsl", "docker", "vpn", "tailscale", "loopback", "pseudo")


def lan_ips() -> list[dict]:
    found: list[tuple[str, str]] = []
    try:
        import psutil
        for name, addrs in psutil.net_if_addrs().items():
            for a in addrs:
                if a.family == socket.AF_INET and not a.address.startswith(("127.", "169.254.")):
                    found.append((name, a.address))
    except ImportError:
        pass
    if not found:
        try:
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.connect(("8.8.8.8", 80))
            found.append(("default", s.getsockname()[0]))
            s.close()
        except OSError:
            found.append(("loopback", "127.0.0.1"))

    def rank(item):
        name, ip = item
        r = 0 if ip.startswith("192.168.") else 1 if ip.startswith("10.") else 2 if ip.startswith("172.") else 3
        return r + (10 if any(v in name.lower() for v in _VIRTUAL) else 0)

    return [{"name": n, "ip": ip} for n, ip in sorted(found, key=rank)]


def pairing_uri(ip: str, ws_port: int, udp_port: int, token: str, name: str | None = None) -> str:
    return f"astroplay://{ip}:{ws_port}?k={token}&u={udp_port}&n={quote(name or socket.gethostname())}"


def qr_path(text: str, border: int = 2) -> dict:
    """QR as one SVG path (merged horizontal runs) so the UI can theme it with CSS."""
    import segno
    m = segno.make(text, error="m", micro=False).matrix
    n = len(m)
    d = []
    for y, row in enumerate(m):
        x = 0
        while x < n:
            if row[x]:
                x0 = x
                while x < n and row[x]:
                    x += 1
                d.append(f"M{x0 + border} {y + border}h{x - x0}v1h-{x - x0}z")
            else:
                x += 1
    return {"size": n + 2 * border, "d": "".join(d)}
