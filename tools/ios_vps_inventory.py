#!/usr/bin/env python3
"""Read-only inventory of the live iOS integration. No credentials or source text emitted."""
import hashlib
import json
from pathlib import Path
import ast

PATHS = (
    "/opt/lampo/server/api.py",
    "/opt/lampo/server/ios_bridge.py",
    "/opt/lampo/server/push.py",
    "/opt/lampo/server/reliability.py",
    "/var/www/lampo-svit/app/core.php",
    "/var/www/lampo-svit/app/pwa-api.php",
)
def inspect(path):
    p = Path(path)
    if not p.is_file():
        return {"path": path, "present": False}
    raw = p.read_bytes()
    row = {"path": path, "present": True, "sha256": hashlib.sha256(raw).hexdigest()}
    if p.suffix == ".py":
        tree = ast.parse(raw)
        row["imports_ios_bridge"] = any(isinstance(n, (ast.Import, ast.ImportFrom)) and (
            getattr(n, "module", None) == "ios_bridge" or any(a.name == "ios_bridge" for a in n.names))
            for n in ast.walk(tree))
        row["push_routes"] = sorted({n.value for n in ast.walk(tree)
            if isinstance(n, ast.Constant) and isinstance(n.value, str) and
            n.value in {"/ios-push/config", "/ios-push/register", "/ios-push/test",
                        "/ios-push/status", "/ios-push/ack"}})
    return row

if __name__ == "__main__":
    print(json.dumps([inspect(p) for p in PATHS], indent=2))
