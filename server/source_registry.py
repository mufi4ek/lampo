"""Exact source endpoints by region. No arbitrary upstream URLs."""
from dataclasses import dataclass
from urllib.parse import urlsplit
import regional_adapters as regional
import regional09
import regional11

DTEK={"kyiv":"kem","kyiv-region":"krem","odesa":"oem","dnipro":"dnem","cek":"dnem"}

@dataclass(frozen=True)
class Source:
    region:str
    key:str
    name:str
    url:str
    endpoints:tuple
    def allows(self,url):
        return url in self.endpoints

def build_registry():
    registry={}
    for region,host in DTEK.items():
        url=f"https://www.dtek-{host}.com.ua/ua/shutdowns"
        registry[region]=(Source(region,"engine:dtek","ДТЕК · Lampo",url,(url,)),)
    extra={
        "mykolaiv-oe":(regional.MK_ACTIVE,regional.MK_QUEUES,regional.MK_TIMES),
        "lviv-oe":(regional.LV_TODAY,regional.LV_TOMORROW),
        "chernivtsi-oe":(regional.CV_TODAY,regional.CV_TOMORROW),
    }
    for region,(key,name,url) in regional.SOURCES.items():
        registry[region]=(Source(region,key,name,url,extra[region]),)
    for region,(key,name,url) in regional09.SOURCES.items():
        registry[region]=(Source(region,key,name,url,(url,)),)
    registry["sumy-oe"]=(Source("sumy-oe",regional11.KEY,regional11.NAME,regional11.NEWS,(regional11.NEWS,)),)
    for items in registry.values():
        for spec in items:
            for url in spec.endpoints:
                parts=urlsplit(url)
                if parts.scheme!="https" or not parts.hostname or parts.username or parts.password or parts.fragment or parts.port not in (None,443):
                    raise ValueError("invalid_registry_url")
    return registry

REGISTRY=build_registry()
def get(region,key,url):
    return next((spec for spec in REGISTRY.get(region,()) if spec.key==key and spec.url==url),None)
def sources(region):
    return [(s.key,s.name,s.url) for s in REGISTRY.get(region,())]
