"""Check public Maven coordinates in the two runtime notice files against OSV."""
import json
import re
from pathlib import Path
from urllib.request import Request, urlopen

root = Path(__file__).resolve().parents[1] / "licenses"
coordinates = set()
for platform in ("Android", "Windows"):
    inventory = (root / f"GMTask-{platform}.txt").read_text(encoding="utf-8")
    entries = re.findall(r"^[\w.-]+:[\w.-]+:[\w.+-]+$", inventory, re.M)
    if not entries:
        raise SystemExit(f"Empty {platform} inventory")
    coordinates.update(entries)

queries = []
for coordinate in sorted(coordinates):
    name, version = coordinate.rsplit(":", 1)
    queries.append({"package": {"ecosystem": "Maven", "name": name}, "version": version})
request = Request("https://api.osv.dev/v1/querybatch", json.dumps({"queries": queries}).encode(),
                  headers={"Content-Type": "application/json"})
with urlopen(request, timeout=45) as response:
    results = json.load(response)["results"]
if len(results) != len(queries):
    raise SystemExit("Incomplete OSV response")
matches = 0
for coordinate, result in zip(sorted(coordinates), results):
    for issue in result.get("vulns", []):
        print(coordinate, issue["id"])
        matches += 1
print(f"{len(queries)} Maven coordinates checked, {matches} advisory matches")
raise SystemExit(int(matches > 0))
