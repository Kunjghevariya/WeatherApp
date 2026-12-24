#!/usr/bin/env bash
# Run from a disposable checkout. Never publish or sign a release.
set -eu
cd "$(dirname "$0")/.."
export CI=true EXPO_NO_TELEMETRY=1
phase=${1:-all}
case "$phase" in all|checks|android) ;; *) echo 'Expected all, checks or android' >&2; exit 2;; esac
failed=0
check() {
  printf '\n== %s ==\n' "$*"
  "$@" || { echo "FAILED $*" >&2; failed=1; }
}
if [[ "$phase" != android ]]; then
  check python3 scripts/check-listing.py
fi
if [[ "$phase" != checks ]]; then
  if [[ ! -e debug.keystore ]]; then
    keytool -genkeypair -keystore debug.keystore -alias androiddebugkey -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10 -dname "CN=CI Debug"
  fi
  export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Drobolectric.dependency.repo.url=https://repo.maven.apache.org/maven2"
  gradle() {
    bash gradlew --no-daemon --no-parallel --max-workers=1 --continue \
      -Pkotlin.compiler.execution.strategy=in-process \
      "-Dorg.gradle.jvmargs=${LOCAL_CI_JVMARGS:--Xmx2048m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8}" "$@"
  }
  check gradle :app:testStandardDebugUnitTest :app:assembleStandardDebug :app:lintStandardDebug
  check python3 - <<'PYTHON'
from collections import Counter
from pathlib import Path
import xml.etree.ElementTree as ET

reports = sorted(Path("app/build/reports").glob("lint-results-*ebug.xml"))
if len(reports) != 1:
    raise SystemExit("Expected a single Android debug lint report")
issues = ET.parse(reports[0]).getroot().findall("issue")
print("Lint findings", Counter(i.get("severity") for i in issues))
print("Lint categories", Counter(i.get("id") for i in issues))
for issue in issues:
    loc = issue.find("location")
    if loc is not None:
        file = loc.get("file", "").split("/src/")[-1]
        print("Finding", issue.get("id"), file, loc.get("line", "-"), issue.get("message", "")[:250])
if issues:
    raise SystemExit("Expected a clean WeatherFlow Android lint report")
PYTHON
  if [[ "${LOCAL_CI_EMULATOR:-0}" == 1 ]]; then check bash scripts/test-emulator.sh; fi
fi
exit "$failed"
