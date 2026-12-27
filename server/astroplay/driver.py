"""One-click ViGEmBus installer (downloads the official signed setup, runs it elevated)."""
from __future__ import annotations

import json
import os
import tempfile
import urllib.request
from pathlib import Path

FALLBACK = "https://github.com/nefarius/ViGEmBus/releases/download/v1.22.0/ViGEmBus_1.22.0_x64_x86_arm64.exe"
API = "https://api.github.com/repos/nefarius/ViGEmBus/releases/latest"


def _asset_url() -> str:
    try:
        req = urllib.request.Request(API, headers={"User-Agent": "AstroPlay"})
        with urllib.request.urlopen(req, timeout=15) as r:
            for a in json.load(r).get("assets", []):
                if a["name"].lower().endswith(".exe") and "vigembus" in a["name"].lower():
                    return a["browser_download_url"]
    except Exception:  # noqa: BLE001
        pass
    return FALLBACK


def download_and_run() -> tuple[bool, str]:
    if os.name != "nt":
        return False, "Windows only"
    try:
        url = _asset_url()
        dst = Path(tempfile.gettempdir()) / "ViGEmBus_setup.exe"
        req = urllib.request.Request(url, headers={"User-Agent": "AstroPlay"})
        with urllib.request.urlopen(req, timeout=60) as r, open(dst, "wb") as f:
            f.write(r.read())
        import ctypes
        # "runas" => UAC prompt; /passive shows progress only, /norestart leaves the reboot decision to the user
        rc = ctypes.windll.shell32.ShellExecuteW(None, "runas", str(dst), "/passive /norestart", None, 1)
        return (rc > 32), ("started" if rc > 32 else f"ShellExecute code {rc}")
    except Exception as e:  # noqa: BLE001
        return False, f"{type(e).__name__}: {e}"
