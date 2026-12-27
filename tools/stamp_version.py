"""python tools/stamp_version.py 1.2.3  -> writes the version into the PC app (Android reads VERSION_NAME from the env)."""
import pathlib, re, sys
p = pathlib.Path(__file__).resolve().parents[1] / "server" / "astroplay" / "__init__.py"
p.write_text(re.sub(r'VERSION = ".*?"', f'VERSION = "{sys.argv[1]}"', p.read_text()))
print("stamped", sys.argv[1])
