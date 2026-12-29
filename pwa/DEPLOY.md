# PWA 1.7.0 (build 152)

Independent read-only web client; existing production website is not replaced. Serve the contents of this directory (excluding tests) over HTTPS under /pwa/ or on a staging origin. Node 22: run `node --test pwa/tests/*.test.mjs` from repository root.

The browser requests only same-origin /pwa-api/catalog and /pwa-api/<region>.json. Configure a reverse proxy to the existing loopback Lampo API (default 127.0.0.1:8765). Use the existing protected LAMPO_WEB_TOKEN, never an Android/device/admin token. The token stays server-side; do not commit it, expose it in JavaScript, log it, or forward arbitrary paths. Example Nginx locations (review against actual vhost):

```nginx
location = /pwa-api/catalog {
    limit_except GET { deny all; }
    proxy_pass http://127.0.0.1:8765/catalog;
    include /etc/nginx/lampo-web-secret.conf;
    proxy_set_header Authorization "";
    proxy_set_header X-Firebase-AppCheck "";
    proxy_set_header X-Real-IP $remote_addr;
}
location ~ ^/pwa-api/([a-z0-9-]{1,64}\.json)$ {
    limit_except GET { deny all; }
    proxy_pass http://127.0.0.1:8765/$1;
    include /etc/nginx/lampo-web-secret.conf;
    proxy_set_header Authorization "";
    proxy_set_header X-Firebase-AppCheck "";
    proxy_set_header X-Real-IP $remote_addr;
}
location /pwa-api/ { return 404; }
```

Protected include contains only proxy_set_header X-Lampo-Web-Token with the actual server credential. Restrict staging access as appropriate; retain backend quotas and App Check for Android. Preserve ETag and X-Lampo-Checked-At. Validate nginx -t and test 200, 304, 401, 403, 429, offline, invalid/older payload, HTTPS install and service worker scope before deployment. No arbitrary forwarding or writes. Browser stores at most 20 local labels and 8 regional schedules; shell cache excludes API. Local labels are not sent to server. Clear site storage to remove local data.

This increment does not implement cloud account/address synchronization, authenticated Web Push, automatic address directory lookup, or full Android parity. Shared fixtures cover half-hour encoding in Java and JS. Existing API 1.6.4 unchanged. No production deployment performed.
