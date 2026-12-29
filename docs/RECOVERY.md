# Recovery gate

Production has local iOS bridge and push changes not yet reconciled with GitHub. Never deploy the repository server archive directly. First obtain a restricted backup of the production source, database, service configuration and credential references. Store signing keystore and passwords separately in encrypted backups; never commit them. Reconcile and test on staging, verify health and iOS push, then request deployment approval. Document rollback and test restoration before enabling automated deployment.
