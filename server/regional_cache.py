"""Bounded process-local cache of atomically published regional JSON."""
from collections import OrderedDict
from copy import deepcopy
import hashlib
import io
import re
import json
import os
from pathlib import Path
from reliability import checked_at, revision, confirmed_suspension, status_summary
from datetime import datetime
from normalize import KYIV
from data_engine import excluded_schedule


def signature(st):
    return st.st_dev, st.st_ino, st.st_size, st.st_mtime_ns, st.st_ctime_ns


class Entry:
    def __init__(self, stamp, data):
        self.stamp = stamp
        self.data = data
        self.weight = max(1024, stamp[2] * 12)
        self.response = None
        self.response_state = None

    def wire(self, groups=None, now=None):
        now=now or datetime.now(KYIV)
        # Production supplies the operator's full group registry; callers using
        # the old cache interface still receive a compatible payload.
        if groups is None:
            groups={g[3:] for rows in self.data["fact"]["data"].values() if isinstance(rows,dict)
                    for g in rows if isinstance(g,str) and g.startswith("GPV")}
        status=status_summary(self.data,groups,now)
        suspended=confirmed_suspension(self.data,now)
        state=(status,suspended)
        if self.response is None or self.response_state!=state:
            data = dict(self.data)
            checked = checked_at(data)
            data.pop("checkedAt", None)
            if data.get("sourceOrigin")=="third-party-mirror" or data.get("sourceKind") in {"dtek-mirror","public-mirror"} and data.get("sourceOrigin")!="official":
                data["attention"]=None
                data.pop("operationalNotice",None)
            data["scheduleSuspended"] = suspended
            data["dataStatus"] = status
            self.response_state = state
            data["revision"] = revision(data)
            # Beta9 requires the historical DTEK wire enum. Keep actual provenance explicit.
            if data.get("sourceKind")=="operator" and data.get("regionId") in {"kyiv","kyiv-region","odesa","dnipro"}:
                data["sourceOrigin"]=data.get("sourceOrigin","operator-feed")
                data["sourceKind"]="dtek-mirror"
            raw = json.dumps(data, ensure_ascii=False, separators=(",", ":")).encode()
            self.response = raw, '"' + hashlib.sha256(raw).hexdigest() + '"', checked
        return self.response


class RegionalCache:
    """Single event-loop owner. Stat on each access; never serve deleted data.
    The weight budget is approximate, not an RSS guarantee.
    """
    def __init__(self, root, max_entries=64, max_weight=16*1024*1024, max_file_bytes=8*1024*1024):
        if max_file_bytes <= 0:
            raise ValueError("max_file_bytes must be positive")
        self.max_file_bytes = max_file_bytes
        self.root = Path(root)
        self.max_entries = max_entries
        self.max_weight = max_weight
        self.entries = OrderedDict()
        self.weight = 0

    def invalidate(self, region):
        old = self.entries.pop(region, None)
        if old is not None:
            self.weight -= old.weight

    def _entry(self, region):
        if not isinstance(region, str) or not re.fullmatch(r"[a-zA-Z0-9_-]{1,80}", region):
            return None
        path = self.root / (region + ".json")
        try:
            stamp = signature(path.stat())
            hit = self.entries.get(region)
            if hit is not None and hit.stamp == stamp:
                self.entries.move_to_end(region)
                return hit
            self.invalidate(region)
            if stamp[2] > self.max_file_bytes:
                return None
            with path.open("rb") as stream:
                before = signature(os.fstat(stream.fileno()))
                if before[2] > self.max_file_bytes:
                    return None
                raw = stream.read(self.max_file_bytes + 1)
                if len(raw) > self.max_file_bytes:
                    return None
                after = signature(os.fstat(stream.fileno()))
            data = json.load(io.StringIO(raw.decode("utf-8")))
            if before != after or after != signature(path.stat()):
                return None
            if not (isinstance(data, dict) and isinstance(data.get("fact"), dict)
                    and isinstance(data["fact"].get("data"), dict)
                    and all(isinstance(rows,dict) and all(isinstance(row,dict) for row in rows.values())
                            for rows in data["fact"]["data"].values())):
                return None
        except (OSError, ValueError, RecursionError):
            self.invalidate(region)
            return None
        if excluded_schedule(data):
            return None
        entry = Entry(after, data)
        if self.max_entries > 0 and entry.weight <= self.max_weight:
            self.entries[region] = entry
            self.weight += entry.weight
            while len(self.entries) > self.max_entries or self.weight > self.max_weight:
                self.invalidate(next(iter(self.entries)))
        return entry

    def read(self, region):
        entry = self._entry(region)
        return deepcopy(entry.data) if entry is not None else None

    def wire(self, region, groups=None, now=None):
        entry = self._entry(region)
        return entry.wire(groups,now) if entry is not None else None

