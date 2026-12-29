"""Private beta device tokens and optional Firebase App Check enforcement."""
import argparse, hashlib, os, secrets, sqlite3, time, re, asyncio, logging
LOG=logging.getLogger('lampo.appcheck')
from pathlib import Path
from collections import OrderedDict

TOKEN=re.compile(r"lp_[A-Za-z0-9_-]{43}")
PROJECT="793244762925"
APP="1:793244762925:android:ca5a5712552a08645589a4"
def digest(s):return hashlib.sha256(s.encode()).hexdigest()
class Devices:
    def __init__(self,path):
        self.db=sqlite3.connect(path,timeout=5)
        self.db.execute("CREATE TABLE IF NOT EXISTS access_devices(id TEXT PRIMARY KEY,hash TEXT UNIQUE NOT NULL,expires INTEGER NOT NULL)")
        self.db.commit()
    def issue(self,days=30):
        if not 1<=days<=90:raise ValueError("days must be 1..90")
        token="lp_"+secrets.token_urlsafe(32)
        device=secrets.token_hex(12)
        with self.db:self.db.execute("INSERT INTO access_devices VALUES(?,?,?)",(device,digest(token),int(time.time())+days*86400))
        return device,token
    def verify(self,token):
        if not TOKEN.fullmatch(token):return None
        row=self.db.execute("SELECT id FROM access_devices WHERE hash=? AND expires>?",(digest(token),int(time.time()))).fetchone()
        return row[0] if row else None
    def revoke(self,device):
        with self.db:return self.db.execute("DELETE FROM access_devices WHERE id=?",(device,)).rowcount
class Limits:
    def __init__(self,max_entries=4096):self.rows=OrderedDict();self.max_entries=max_entries
    def allow(self,key,limit,window):
        now=time.monotonic()
        start,count=self.rows.pop(key,(now,0))
        if now-start>=window:start,count=now,0
        self.rows[key]=(start,count+1)
        while len(self.rows)>self.max_entries:self.rows.popitem(last=False)
        return count<limit
class AppCheck:
    def __init__(self):self.keys=None;self.lock=asyncio.Lock();self.last_diagnostics={}
    def diagnostic(self,reason):
        if os.environ.get('LAMPO_AUTH_DIAGNOSTICS','0')!='1':return
        now=time.monotonic()
        if now-self.last_diagnostics.get(reason,-1000)>=10:
            self.last_diagnostics[reason]=now
            LOG.warning('App Check: %s',reason)
    async def verify(self,token):
        if not token or len(token)>8192:
            self.diagnostic('missing token' if not token else 'oversized token');return False
        try:
            import jwt
            header=jwt.get_unverified_header(token)
            if header.get("alg")!="RS256" or header.get("typ")!="JWT":
                self.diagnostic("invalid JWT header");return False
            if self.keys is None:
                self.keys=jwt.PyJWKClient("https://firebaseappcheck.googleapis.com/v1/jwks",cache_jwk_set=True,lifespan=3600,timeout=5)
            async with self.lock:
                key=await asyncio.to_thread(self.keys.get_signing_key_from_jwt,token)
            claims=jwt.decode(token,key.key,algorithms=["RS256"],audience="projects/"+PROJECT,
                              issuer="https://firebaseappcheck.googleapis.com/"+PROJECT,
                              options={"require":["exp","iss","aud","sub","iat"]})
            valid=claims["sub"]==APP
            self.diagnostic("verified" if valid else "wrong app ID")
            return valid
        except Exception as exc:
            self.diagnostic("verification failed: "+type(exc).__name__);return False
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--db",default=os.path.join(os.environ.get("LAMPA_CACHE","/var/lib/lampo"),"access.sqlite3"))
    sub=parser.add_subparsers(dest="action",required=True)
    issue=sub.add_parser("issue");issue.add_argument("--days",type=int,default=30)
    sub.add_parser("list");revoke=sub.add_parser("revoke");revoke.add_argument("id")
    args=parser.parse_args()
    os.umask(0o077)
    if not Path(args.db).is_file():raise SystemExit("Start Lampo API first to initialize database")
    devices=Devices(args.db)
    if args.action=="issue":
        device,token=devices.issue(args.days);print("Device ID:",device);print("Token:",token)
    elif args.action=="list":
        from datetime import datetime,timezone
        for device,expires in devices.db.execute("SELECT id,expires FROM access_devices ORDER BY expires"):
            print(device,datetime.fromtimestamp(expires,timezone.utc).isoformat())
    else:print("Revoked:",devices.revoke(args.id))
    devices.db.close()
if __name__=="__main__":main()
