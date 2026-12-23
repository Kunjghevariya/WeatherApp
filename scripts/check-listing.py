"""Check the English Play draft and website before building."""
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
kit = (root / "docs/PLAYSTORE_PRODUCTION_KIT.md").read_text(encoding="utf-8")
site = (root / "public/index.html").read_text(encoding="utf-8")
for field, limit in [("App Title", 30), ("Short Description", 80), ("Full Description", 4000)]:
    matches = re.findall(r"^### " + field + r"[^\n]*\n(.*?)(?=^##|\Z)", kit, re.S | re.M)
    if len(matches) != 1 or not 0 < len(matches[0].strip()) <= limit:
        raise SystemExit(f"Missing, duplicate or too long: {field}")
for name, copy in [("store", kit), ("website", site)]:
    if "MET Norway" not in copy or re.search(r"certified|guaranteed accuracy|100% accurate|zero guesswork|absolute precision", copy, re.I):
        raise SystemExit(f"Review forecast attribution or unsupported claims on {name}")
print("WeatherFlow listing checks passed")
