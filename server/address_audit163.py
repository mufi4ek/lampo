"""Read-only aggregate freshness report for a staging address index."""
import argparse
import json
from address_index160 import AddressIndex

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--db",required=True)
    args=p.parse_args()
    print(json.dumps(AddressIndex(args.db).freshness(),ensure_ascii=False,indent=2))
