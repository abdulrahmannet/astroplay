"""Install vgamepad WITHOUT running its setup.py.

vgamepad's setup.py launches an interactive ViGEmBus installer (msiexec) on Windows, which hangs CI forever.
We only need the python package + its bundled ViGEmClient.dll, so we unpack the sdist and copy the package.
"""
import io, json, shutil, site, tarfile, urllib.request
from pathlib import Path

VERSION = "0.2.0"
meta = json.load(urllib.request.urlopen(f"https://pypi.org/pypi/vgamepad/{VERSION}/json", timeout=30))
url = next(u["url"] for u in meta["urls"] if u["packagetype"] == "sdist")
data = urllib.request.urlopen(url, timeout=120).read()
dest = Path(site.getsitepackages()[-1])
with tarfile.open(fileobj=io.BytesIO(data)) as t:
    members = [m for m in t.getmembers() if "/vgamepad/" in m.name and "/test/" not in m.name and not m.name.endswith(".msi")]
    t.extractall("_vg_tmp", members=members)
src = next(Path("_vg_tmp").glob("vgamepad-*/vgamepad"))
shutil.rmtree(dest / "vgamepad", ignore_errors=True)
shutil.copytree(src, dest / "vgamepad")
shutil.rmtree("_vg_tmp")
print("vgamepad", VERSION, "installed to", dest / "vgamepad")
