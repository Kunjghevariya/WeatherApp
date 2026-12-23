"""Exercise onboarding on the temporary CI emulator without location or network."""
import os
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
            shell("uiautomator", "dump", "/data/local/tmp/weather-view.xml")
            tree = ET.fromstring(shell("cat", "/data/local/tmp/weather-view.xml"))
        except (subprocess.SubprocessError, ET.ParseError):
            time.sleep(1)
            continue
        for node in tree.iter("node"):
            if label in (node.get("text"), node.get("content-desc")):
                return node
        time.sleep(1)
    raise RuntimeError("Expected control not found: " + label)


def tap(label):
    node = wait_for(label)
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def start():
    shell("am", "start", "-W", "-n", PACKAGE + "/com.example.MainActivity")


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
    time.sleep(4)
    # Validate the actual persisted city even when a system dialog overlays the forecast.
    def persisted():
        data = subprocess.check_output(
            ["adb", "exec-out", "run-as", PACKAGE, "cat", "databases/weatherflow.db"],
            timeout=15,
        )
        return b"london_gb" in data

    shell("am", "force-stop", PACKAGE)
    start()
    if not shell("pidof", PACKAGE).strip():
        raise RuntimeError("Relaunch failed")
    # SQLite may still have the transaction in its WAL.
    if not persisted():
        wal = subprocess.check_output(
            ["adb", "exec-out", "run-as", PACKAGE, "cat", "databases/weatherflow.db-wal"],
            timeout=15,
        )
        if b"london_gb" not in wal:
            raise RuntimeError("Missing saved city after restart")
    print("Offline onboarding, cancellation, city persistence and relaunch passed")
