#!/usr/bin/env python3
"""Drives the installed app on a running emulator like a person would and records what happens.

Usage: emulator_check.py APK OUTPUT_DIR
Writes screenshots, frame sheets of the page transitions and logcat; fails on a crash or when a
step does not lead where it should.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

APK, OUT = sys.argv[1], Path(sys.argv[2])
OUT.mkdir(parents=True, exist_ok=True)


def adb(*args, check=True, binary=False, timeout=120):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if check and r.returncode:
        raise SystemExit(f"adb {' '.join(args)} failed: {r.stderr.decode()} {r.stdout.decode()}")
    return r.stdout if binary else r.stdout.decode(errors="replace")


def shell(cmd, **kw):
    return adb("shell", cmd, **kw)


def shot(name):
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def nodes():
    for _ in range(8):
        shell("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml", check=False)
        xml = shell("cat /sdcard/ui.xml", check=False)
        if xml.lstrip().startswith("<?xml"):
            return list(ET.fromstring(xml).iter("node"))
        time.sleep(1)
    raise SystemExit("no UI dump")


def find(label):
    """Centre of the first node showing or describing [label]."""
    for n in nodes():
        if label in (n.get("text"), n.get("content-desc")):
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def wait_for(label, seconds=20):
    end = time.time() + seconds
    while time.time() < end:
        pos = find(label)
        if pos:
            return pos
        time.sleep(0.5)
    shot("missing")
    on_screen = [n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")]
    print("network:", shell("dumpsys connectivity | grep -m3 -iE 'Active default network|NetworkAgentInfo'", check=False))
    raise SystemExit(f"'{label}' did not appear within {seconds} s; on screen: {on_screen}")


def settled(label):
    """Position of [label] once it has stopped moving; buttons spring into place."""
    pos = wait_for(label)
    for _ in range(10):
        time.sleep(0.5)
        again = wait_for(label)
        if again == pos:
            return pos
        print(f"'{label}' still moving: {pos} -> {again}")
        pos = again
    raise SystemExit(f"'{label}' never comes to rest")


def tap(label):
    x, y = settled(label)
    shell(f"input tap {x} {y}")


def record(name, label, seconds=5):
    """Taps [label] with animations slowed down and turns the recording into a sheet of frames."""
    x, y = settled(label)
    shell("settings put global animator_duration_scale 4")
    time.sleep(1)
    rec = subprocess.Popen(["adb", "shell", f"screenrecord --time-limit {seconds + 1} --bit-rate 12000000 /sdcard/{name}.mp4"])
    time.sleep(1.2)
    shell(f"input tap {x} {y}")
    rec.wait(timeout=60)
    shell("settings put global animator_duration_scale 1")
    adb("pull", f"/sdcard/{name}.mp4", str(OUT / f"{name}.mp4"))
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", str(OUT / f"{name}.mp4"),
         "-vf", "mpdecimate=hi=200:lo=100:frac=0.002,scale=270:-1,tile=8x4:padding=6:color=red", "-frames:v", "1", "-vsync", "vfr", str(OUT / f"{name}.png")],
        check=True,
    )


package = re.search(r"package: name='([^']+)'", subprocess.run(["aapt2", "dump", "badging", APK], capture_output=True, text=True, check=True).stdout)[1]
print("package", package)
adb("install", "-r", APK, timeout=300)
shell(f"cmd locale set-app-locales {package} --locales de")
# 360 dp wide, like many phones.
shell("wm size 1080x2340; wm density 480")
shell("logcat -c")
# A freshly booted emulator needs a moment until its network works.
for _ in range(60):
    if "VALIDATED" in shell("dumpsys connectivity | grep NetworkAgentInfo", check=False):
        break
    time.sleep(1)

shell(f"monkey -p {package} -c android.intent.category.LAUNCHER 1")
start = time.time()
wait_for("Speedtest starten", 60)
print(f"started, visible after {time.time() - start:.1f} s")
shot("1_start")

for run in (1, 2):
    tap("Speedtest starten" if run == 1 else "Noch mal")
    wait_for("Stopp", 8)
    time.sleep(5)
    shot(f"2_running_{run}")
    wait_for("Noch mal", 60)
    time.sleep(2)
    shot(f"3_result_{run}")
    print("test", run, [n.get("text") for n in nodes() if n.get("text")])

record("4_open_download", "Download")
shot("5_download_open")
tap("Details schließen")
time.sleep(1.5)
tap("Schließen")
time.sleep(1.5)
record("6_open_history", "Verlauf")
wait_for("Durchschnitt")
shot("7_history")
record("8_close_history", "Zurück")
record("9_open_settings", "Einstellungen")
wait_for("Farben")
shot("10_settings")
tap("Ozean")
time.sleep(1)
shot("11_settings_ocean")

log = shell("logcat -d", timeout=60)
(OUT / "logcat.txt").write_text(log)
crashes = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or f"ANR in {package}" in l or "Verifier rejected class" in l and "flare" in l]
if crashes or not shell(f"pidof {package}", check=False).strip():
    raise SystemExit("crashed:\n" + "\n".join(crashes))
print("no crash, all steps passed")
