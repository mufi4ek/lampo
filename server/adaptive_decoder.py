"""Bounded extraction of literal DisconSchedule JSON, never execute JavaScript."""
import json
import re
from html.parser import HTMLParser

MAX_PAGE = 2 * 1024 * 1024
ALLOWED = frozenset(("fact", "preset", "attention"))
TOKEN = re.compile(r"""//[^\r\n]*|/\*[\s\S]*?\*/|/(?:\\.|\[(?:\\.|[^\]\\\r\n])*\]|[^/\\\r\n])+/[a-zA-Z]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\[\s\S]|[^`\\])*`|[A-Za-z_$][\w$]*|[^\s]""")
ASSIGNMENT = re.compile(r"""DisconSchedule\s*(?:\.\s*(?P<dot>fact|preset|attention)\b|\[\s*["'](?P<bracket>fact|preset|attention)["']\s*\])\s*=\s*(?!=)""")

class Scripts(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=False)
        self.active=False
        self.parts=[]
    def handle_starttag(self,tag,attrs):
        if tag=="script":
            attr=dict(attrs)
            self.active=not attr.get("src") and attr.get("type","").lower() in ("","text/javascript","application/javascript","module")
    def handle_endtag(self,tag):
        if tag=="script":self.active=False
    def handle_data(self,data):
        if self.active:self.parts.append(data)

def unique(items):
    result={}
    for k,v in items:
        if k in result:raise ValueError("duplicate_json_key")
        result[k]=v
    return result

def reject_constant(value):
    raise ValueError("nonfinite_json")

JSON=json.JSONDecoder(object_pairs_hook=unique,parse_constant=reject_constant)

def decode_all(page):
    if not isinstance(page,str) or len(page.encode("utf-8"))>MAX_PAGE:
        raise ValueError("oversized_page")
    parser=Scripts()
    parser.feed(page);parser.close()
    scripts=parser.parts
    # Public script-only payloads and replay fixtures may omit HTML. Do not
    # scan arbitrary HTML text, attributes or query strings as JavaScript.
    if not scripts and re.match(r"\s*DisconSchedule\s*[.\[]",page):
        scripts=[page]
    results={};broken=set()
    for script in scripts:
        pos=0;previous=None
        while True:
            token=TOKEN.search(script,pos)
            if token is None:break
            pos=token.end()
            value=token.group()
            if value.startswith(("//","/*")):continue
            # Statement-boundary constraint excludes expressions and quoted
            # assignments. Reject ambiguous formats instead of guessing.
            if value=="DisconSchedule" and (previous is None or previous in (";","}")):
                match=ASSIGNMENT.match(script,token.start())
                if match:
                    name=match["dot"] or match["bracket"]
                    try:
                        decoded,end=JSON.raw_decode(script,match.end())
                        if not isinstance(decoded,dict):raise ValueError("nonobject_json")
                        tail=script[end:].lstrip()
                        if tail and not tail.startswith(";"):raise ValueError("nonliteral_assignment")
                        if name in results and results[name]!=decoded:raise ValueError("conflicting_assignments")
                        results[name]=decoded
                        pos=end
                        previous="}"
                        continue
                    except (ValueError,RecursionError):
                        broken.add(name)
            previous=value
    for name in broken:results.pop(name,None)
    return results,broken

def decode(page,name):
    if name not in ALLOWED:raise ValueError("unknown_assignment")
    result,broken=decode_all(page)
    if name in broken:raise ValueError("invalid_or_conflicting_assignment")
    return result.get(name)
