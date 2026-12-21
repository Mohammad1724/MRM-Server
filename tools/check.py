#!/usr/bin/env python3
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
errors = []
main = (root/"app/src/main/java/com/mrm/server/MainActivity.kt").read_text()
if "BottomNavigation" in main or "NavigationBar" in main:
    errors.append("bottom navigation found; approved design is vertical dock only")
if "VerticalDock" not in main:
    errors.append("vertical dock missing")
manifest = (root/"app/src/main/AndroidManifest.xml").read_text()
if 'android:allowBackup="false"' not in manifest:
    errors.append("allowBackup must be false")
needle = 'StrictHostKeyChecking", "no"'
for p in root.rglob("*.kt"):
    t = p.read_text()
    if needle in t and "TODO(stage2)" not in t:
        errors.append(f"{p}: host-key bypass without pinning TODO")
print("\n".join(errors) if errors else "gates OK")
sys.exit(1 if errors else 0)
