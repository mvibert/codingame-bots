#!/bin/bash
# usage: cgtest.sh File.java [tests...]
cg() { curl -s -H "Authorization: Bearer $(cat ~/.config/codingame/token)" "$@"; }
API=https://www.codingame.com/api/v1
SRC=$1; shift; TOT=0
for t in ${@:-1 2 3 4 5}; do
  OUT=$(jq -n --rawfile code "$SRC" --argjson t $t '{language: "Java", code: $code, testcase: $t}' \
   | cg -X POST "$API/puzzles/mars-lander/test-games?wait=30" -H 'Content-Type: application/json' --data-binary @-)
  R=$(printf '%s' "$OUT" | python3 -I -c '
import json,sys,re
d=json.load(sys.stdin)
if d.get("status")!="done": print("ERR", d.get("status"), d.get("detail") or d.get("hint")); sys.exit()
L=d["log"].splitlines(); ok="Success" in [l for l in L if "referee:" in l][-1]
fuel=[int(l.split("=")[-1]) for l in L if "metadata: fuel" in l][0]
gens=[int(re.search(r"gens=(\d+)",l).group(1)) for l in L if "gens=" in l]
print(("OK" if ok else "CRASH"), fuel, "medgens=%d"%sorted(gens)[len(gens)//2], "resync" if "resync" in d["log"] else "")')
  echo "T$t $R"; F=$(echo "$R" | awk '$1=="OK"{print $2}'); TOT=$((TOT+${F:-0}))
  sleep 2
done
echo "TOTAL $TOT"
