"""Exercise onboarding on the temporary CI emulator without location or network."""
import os
from pathlib import Path
import sqlite3
import tempfile
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.osquareapps.weather"


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], timeout=25, text=True)


def wait_for(label):
    for _ in range(10):
        try:
            output = shell("uiautomator", "dump", "/data/local/tmp/weather-view.xml")
            if "dumped" not in output.lower():
                time.sleep(1)
                continue
            tree = ET.fromstring(shell("cat", "/data/local/tmp/weather-view.xml"))
        except (subprocess.SubprocessError, ET.ParseError):
            time.sleep(1)
            continue
        for node in tree.iter("node"):
            if label in (node.get("text"), node.get("content-desc"), node.get("resource-id")):
                return node
        time.sleep(1)
    raise RuntimeError("Expected control not found: " + label)


def tap(label):
    node = wait_for(label)
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def start():
    result = shell("am", "start", "-W", "-n", PACKAGE + "/com.example.MainActivity")
    print(result, flush=True)
    if "Status: ok" not in result or "Activity: " + PACKAGE + "/" not in result:
        raise RuntimeError("Android did not confirm launch")


def check_saved_city():
    # Copy the stopped test app's SQLite files to the disposable runner.
    with tempfile.TemporaryDirectory() as folder:
        db = Path(folder) / "weatherflow.db"
        for suffix in ("", "-wal"):
            result = subprocess.run(
                ["adb", "exec-out", "run-as", PACKAGE, "cat", "databases/" + db.name + suffix],
                stdout=subprocess.PIPE, timeout=15,
            )
            if suffix and not result.stdout.startswith((bytes.fromhex("377f0682"), bytes.fromhex("377f0683"))):
                continue
            Path(str(db) + suffix).write_bytes(result.stdout)
        with sqlite3.connect(db) as conn:
            cities = conn.execute("SELECT id FROM saved_cities").fetchall()
            prefs = conn.execute("SELECT isOnboardingCompleted, useGpsLocation FROM user_preferences").fetchall()
            if cities != [("london_gb",)] or prefs != [(1, 0)]:
                raise RuntimeError("Wrong city or onboarding preferences after confirmation")
        print("Verified exactly one city, manual choice and saved preferences", flush=True)


if __name__ == "__main__":
    if os.environ.get("GITHUB_ACTIONS") != "true" or os.environ.get("ANDROID_SERIAL") != "emulator-5554":
        raise SystemExit("Disposable CI emulator required")
    start()
    tap("Search for a city")
    wait_for("London")
    tap("Back")
    wait_for("Use my location")
    tap("Search for a city")
    tap("London")
    # Android 14 leaves the system permission activity on top until the user responds.
    tap("com.android.permissioncontroller:id/permission_deny_button")
    time.sleep(3)
    if not shell("pidof", PACKAGE).strip():
        raise RuntimeError("App exited after selection")
    shell("am", "force-stop", PACKAGE)
    check_saved_city()
    time.sleep(1)
    start()
    time.sleep(6)
    if not shell("pidof", PACKAGE).strip():
        raise RuntimeError("App exited on relaunch")
    shell("uiautomator", "dump", "/data/local/tmp/relaunch.xml")
    tree = ET.fromstring(shell("cat", "/data/local/tmp/relaunch.xml"))
    nodes = list(tree.iter("node"))
    if not any(node.get("package") == PACKAGE for node in nodes):
        raise RuntimeError("WeatherFlow did not resume to the foreground")
    if any("permissioncontroller" in node.get("package", "") or
           "Search for a city" in (node.get("text"), node.get("content-desc")) for node in nodes):
        raise RuntimeError("Onboarding or a denied permission request repeated")
    print("Offline onboarding, cancellation, notification denial, city persistence and relaunch passed")
