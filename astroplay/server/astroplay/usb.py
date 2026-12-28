"""USB: `adb reverse` so the phone reaches the PC at 127.0.0.1, with optional one-click adb download."""
from __future__ import annotations

import io
import os
import shutil
import subprocess
import urllib.request
import zipfile
from pathlib import Path

_NOWIN = 0x08000000 if os.name == "nt" else 0   # CREATE_NO_WINDOW
APPDATA = Path(os.environ.get("APPDATA", Path.home())) / "AstroPlay"
ADB_DIR = APPDATA / "adb"
ADB_ZIP = "https://dl.google.com/android/repository/platform-tools-latest-windows.zip"
ADB_FILES = ("adb.exe", "AdbWinApi.dll", "AdbWinUsbApi.dll")


def find_adb() -> str | None:
    local = ADB_DIR / "adb.exe"
    if local.exists():
        return str(local)
    p = shutil.which("adb")
    if p:
        return p
    for base in (os.environ.get("LOCALAPPDATA"), os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")):
        if base:
            for rel in ("Android/Sdk/platform-tools/adb.exe", "platform-tools/adb.exe",
                        "Microsoft/WinGet/Links/adb.exe"):
                c = Path(base) / rel
                if c.exists():
                    return str(c)
    return None


def _run(adb: str, *args: str, timeout: int = 12) -> subprocess.CompletedProcess:
    return subprocess.run([adb, *args], capture_output=True, text=True, timeout=timeout, creationflags=_NOWIN)


def status(ws_port: int) -> dict:
    """{adb, devices:[serial], unauthorized, reversed}  (cheap; safe to poll every few seconds)"""
    adb = find_adb()
    out = {"adb": bool(adb), "devices": [], "unauthorized": 0, "reversed": False}
    if not adb:
        return out
    try:
        lines = _run(adb, "devices").stdout.strip().splitlines()[1:]
        for l in lines:
            parts = l.split()
            if len(parts) >= 2:
                if parts[1] == "device":
                    out["devices"].append(parts[0])
                elif parts[1] == "unauthorized":
                    out["unauthorized"] += 1
        if out["devices"]:
            rv = _run(adb, "reverse", "--list").stdout
            out["reversed"] = f"tcp:{ws_port}" in rv
    except (subprocess.SubprocessError, OSError):
        pass
    return out


def setup_reverse(ws_port: int) -> tuple[bool, str]:
    adb = find_adb()
    if not adb:
        return False, "adb_missing"
    try:
        r = _run(adb, "reverse", f"tcp:{ws_port}", f"tcp:{ws_port}")
        return (r.returncode == 0), (r.stderr or r.stdout).strip()
    except (subprocess.SubprocessError, OSError) as e:
        return False, str(e)


def install_adb(progress=lambda msg: None) -> tuple[bool, str]:
    """Downloads platform-tools and keeps only the 3 files adb needs (~7 MB on disk)."""
    try:
        progress("download")
        with urllib.request.urlopen(ADB_ZIP, timeout=60) as r:
            data = r.read()
        progress("extract")
        ADB_DIR.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            for name in ADB_FILES:
                with z.open(f"platform-tools/{name}") as src, open(ADB_DIR / name, "wb") as dst:
                    shutil.copyfileobj(src, dst)
        return True, "ok"
    except Exception as e:  # noqa: BLE001
        return False, f"{type(e).__name__}: {e}"
