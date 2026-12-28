"""CI smoke test for the packaged exe: reads run.json written by the app and fetches /api/state + the UI page."""
import json, os, pathlib, sys, urllib.request
run = json.loads((pathlib.Path(os.environ["APPDATA"]) / "AstroPlay" / "run.json").read_text())
base = f"http://127.0.0.1:{run['port']}"
st = json.load(urllib.request.urlopen(urllib.request.Request(base + "/api/state", headers={"X-AstroPlay": run["secret"]}), timeout=5))
page = urllib.request.urlopen(f"{base}/?s={run['secret']}", timeout=5).read().decode()
font = urllib.request.urlopen(base + "/exo2_regular.woff2", timeout=5).read()
assert st["version"] and st["qr"]["size"] > 20 and "astroplay-secret" in page and len(font) > 1000
print("smoke OK", st["version"], "qr", st["qr"]["size"])
