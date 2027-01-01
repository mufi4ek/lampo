const CACHE="lampo-pwa-shell-engine08",ASSETS=["./","./index.html","./style.css","./core.mjs","./app.mjs","./manifest.webmanifest","./icon.svg"];
self.addEventListener("install",e=>e.waitUntil(caches.open(CACHE).then(c=>c.addAll(ASSETS))));
self.addEventListener("activate",e=>e.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k.startsWith("lampo-pwa-shell-")&&k!==CACHE).map(k=>caches.delete(k))))));
self.addEventListener("fetch",e=>{if(e.request.method!=="GET"||new URL(e.request.url).origin!==self.location.origin)return;
 const allowed=ASSETS.map(a=>new URL(a,self.registration.scope).href);
 if(!allowed.includes(e.request.url)&&e.request.mode!=="navigate")return;
 if(e.request.mode==="navigate"&&!allowed.includes(e.request.url))return;
 e.respondWith(fetch(e.request).catch(()=>caches.match(e.request).then(r=>r||Response.error())));
});

