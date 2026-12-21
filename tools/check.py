#!/usr/bin/env python3
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
errors = []
main = (root/"app/src/main/java/com/mrm/server/MainActivity.kt").read_text()
if "VerticalDock" in main:
    errors.append("vertical dock found; user direction is horizontal bottom dock only")
if "HorizontalDock" not in main:
    errors.append("horizontal bottom dock missing")
# Removed by user direction 2026-12-21: greeting + fleet health are useless.
for banned in ("صبح بخیر", "سلامت ناوگان", "HealthRing", "FleetSummary"):
    if banned in main:
        errors.append(f"removed UI reintroduced: {banned}")
# Honest data: no sample servers / invented metrics in the UI layer.
for banned in ("203.0.113", "198.51.100", "192.0.2", "HealthRing(92", "up 456 days"):
    if banned in main:
        errors.append(f"fake sample data in UI: {banned}")
if "emptyList()" not in main:
    errors.append("server list must start empty (no sample servers)")
# Persian digits / latency direction.
if '"$it ms"' in main or " ms\"" in main:
    errors.append("Latin 'ms' latency label; use PersianFormat.latency")
if "PersianFormat.latency" not in main:
    errors.append("latency must go through PersianFormat.latency")
if "LinearProgressIndicator(" in main:
    errors.append("use the RTL-correct custom ResourceBar, not LinearProgressIndicator")
manifest = (root/"app/src/main/AndroidManifest.xml").read_text()
if 'android:allowBackup="false"' not in manifest:
    errors.append("allowBackup must be false")
# Stable signing must stay secret-driven: no keystore/password in the repo.
gradle = (root/"app/build.gradle.kts").read_text()
if "ANDROID_KEYSTORE_PATH" not in gradle:
    errors.append("stable signing config (env-driven) missing")
for p in root.rglob("*"):
    if p.suffix in (".jks", ".keystore", ".p12") and ".git" not in p.parts:
        errors.append(f"keystore file must never be committed: {p.relative_to(root)}")
needle = 'StrictHostKeyChecking", "no"'
for p in root.rglob("*.kt"):
    t = p.read_text()
    if needle in t and "TODO(stage2)" not in t:
        errors.append(f"{p}: host-key bypass without pinning TODO")
print("\n".join(errors) if errors else "gates OK")
sys.exit(1 if errors else 0)
