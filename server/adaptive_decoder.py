"""Decode published JSON assignments without executing upstream JavaScript."""
import json
import re
from html.parser import HTMLParser

MAX_PAGE = 2 * 1024 * 1024
ALLOWED = frozenset(("fact", "preset", "attention"))

class Scripts(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=False)
        self.active = False
        self.parts = []
    def handle_starttag(self, tag, attrs):
        if tag == "script":
            self.active = True
    def handle_endtag(self, tag):
        if tag == "script":
            self.active = False
    def handle_data(self, data):
        if self.active:
            self.parts.append(data)

def decode(page, name):
    if name not in ALLOWED:
        raise ValueError("unknown_assignment")
    if len(page.encode("utf-8")) > MAX_PAGE:
        raise ValueError("oversized_page")
    parser = Scripts()
    parser.feed(page)
    parser.close()
    # Accept both dot and bracket notation. Reject conflicting assignments.
    pattern = re.compile(r'\bDisconSchedule\s*(?:\.\s*' + name +
                         r'\b|\[\s*["\']' + name + r'["\']\s*\])\s*=\s*')
    values = []
    for script in parser.parts:
        for match in pattern.finditer(script):
            try:
                value, end = json.JSONDecoder().raw_decode(script, match.end())
            except (ValueError, RecursionError):
                continue
            tail = script[end:].lstrip()
            if tail and not tail.startswith(";"):
                continue
            values.append(value)
    if not values:
        return None
    if any(value != values[0] for value in values[1:]):
        raise ValueError("conflicting_assignments")
    return values[0]
