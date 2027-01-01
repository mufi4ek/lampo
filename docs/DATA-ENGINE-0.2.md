# Lampo Data Engine 0.2

Supersedes 0.1. YASNO is disabled for schedule ingestion everywhere: no direct endpoint, no library fallback, no publication of previously cached YASNO payloads. Original cache files are retained until replaced by valid data. The address lookup registry and endpoints have not changed. DTEK official site parsing remains first; existing official regional adapters are next where applicable, then current validated mirror data. Respect robots, deny redirects and never bypass access restrictions. If the official site and mirror have no usable data, return no fresh schedule rather than invent one.

Beta9 API compatibility retained. Run `probe_data_engine.py` before deployment. Use the `Lampo-Data-Engine-server` CI artifact for 0.2 and `sha256sum -c lampo-data-engine-0.2.tar.gz.sha256`; see the existing manual update procedure. 100 local server tests pass; actual production source availability remains unverified.
