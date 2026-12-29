"""Audit resolved Android release Maven coordinates against OSV; no secrets are sent."""
import argparse
import json
from pathlib import Path
import time
import urllib.error
import urllib.request

URL = "https://api.osv.dev/v1/querybatch"

def request_batch(queries):
    data = json.dumps({"queries": queries}).encode()
    req = urllib.request.Request(URL, data=data, headers={"Content-Type": "application/json"})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(req, timeout=45) as response:
                return json.load(response)
        except (urllib.error.URLError, TimeoutError) as exc:
            if isinstance(exc, urllib.error.HTTPError) and exc.code < 500 and exc.code != 429:
                raise
            if attempt == 2:
                raise
            time.sleep(5 * (attempt + 1))

def audit(components, query=request_batch):
    coords = sorted({(c["group"], c["name"], c["version"]) for c in components})
    if not coords or any(not all(x) for x in coords):
        raise ValueError("Missing Maven coordinates")
    findings = {}
    pending = [(c, None) for c in coords]
    seen = set()
    while pending:
        batch, pending = pending[:100], pending[100:]
        queries = []
        for (group, name, version), token in batch:
            item = {"package": {"name": group + ":" + name, "ecosystem": "Maven"}, "version": version}
            if token:
                item["page_token"] = token
            queries.append(item)
        results = query(queries).get("results")
        if not isinstance(results, list) or len(results) != len(batch):
            raise ValueError("Incomplete OSV response")
        for (coord, _), result in zip(batch, results):
            ids = result.get("vulns", [])
            if not isinstance(ids, list):
                raise ValueError("Invalid OSV vulnerability list")
            for vuln in ids:
                if not vuln.get("id"):
                    raise ValueError("Missing advisory identifier")
                findings.setdefault(coord, set()).add(vuln["id"])
            token = result.get("next_page_token")
            if token:
                if (coord, token) in seen or len(seen) >= 10000:
                    raise ValueError("Invalid OSV pagination")
                seen.add((coord, token))
                pending.append((coord, token))
    return {"status": "findings" if findings else "clear", "components": len(coords),
            "findings": [{"package": g + ":" + n, "version": v, "ids": sorted(ids)}
                         for (g, n, v), ids in sorted(findings.items())]}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("sbom", type=Path)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    try:
        report = audit(json.loads(args.sbom.read_text())["components"])
    except Exception as exc:
        report = {"status": "error", "error": type(exc).__name__, "findings": []}
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))
    return 0 if report["status"] == "clear" else 1

if __name__ == "__main__":
    raise SystemExit(main())
