"""Opens the UI as a chrome-less desktop window using the Edge/Chrome already on the PC."""
from __future__ import annotations

import os
import shutil
import subprocess
import tempfile
import webbrowser
from pathlib import Path


def find_browser() -> str | None:
    cands = []
    for env in ("PROGRAMFILES(X86)", "PROGRAMFILES", "LOCALAPPDATA"):
        base = os.environ.get(env)
        if base:
            cands += [Path(base) / "Microsoft/Edge/Application/msedge.exe",
                      Path(base) / "Google/Chrome/Application/chrome.exe"]
    for c in cands:
        if c.exists():
            return str(c)
    return shutil.which("msedge") or shutil.which("chrome") or shutil.which("chromium") or shutil.which("google-chrome")


def open_window(url: str, profile_dir: str) -> subprocess.Popen | None:
    """Returns the browser process (wait() on it = window closed) or None if we fell back to a normal tab."""
    exe = find_browser()
    if exe:
        try:
            return subprocess.Popen(
                [exe, f"--app={url}", f"--user-data-dir={profile_dir}", "--window-size=1040,680",
                 "--no-first-run", "--no-default-browser-check", "--disable-extensions",
                 "--disable-background-networking", "--disable-sync", "--disk-cache-size=1"],
                creationflags=0x08000000 if os.name == "nt" else 0)
        except OSError:
            pass
    webbrowser.open(url)
    return None


def new_profile_dir() -> str:
    return tempfile.mkdtemp(prefix="astroplay-ui-")
