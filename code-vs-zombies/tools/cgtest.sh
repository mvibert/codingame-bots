#!/bin/bash
# usage: cgtest.sh File.java [tests...]
cg() { curl -s -H "Authorization: Bearer $(cat ~/.config/codingame/token)" "$@"; }
API=https://www.codingame.com/api/v1
SRC=$1; shift; TOT=0
for t in ${@:-$(seq 1 21)}; do
  OUT=$(jq -n --rawfile code "$SRC" --argjson t $t '{language: "Java", code: $code, testcase: $t}' \
   | cg -X POST "$API/puzzles/code-vs-zombies/test-games?wait=30" -H 'Content-Type: application/json' --data-binary @-)
  printf '%s' "$OUT" > last_$t.json
  R=$(printf '%s' "$OUT" | python3 -I -c '
import json,sys,re
d=json.load(sys.stdin)
if d.get("status")!="done": print("ERR", d.get("status"), d.get("detail") or d.get("hint")); sys.exit()
log=d["log"]; L=log.splitlines()
sc=[l.split("scores:")[-1].strip() for l in L if "scores:" in l]
md=[l.split("metadata:")[-1].strip() for l in L if "metadata:" in l]
sims=[int(m) for m in re.findall(r"sims=(\d+)",log)]
print(sc, md, "medsims=%d"%(sorted(sims)[len(sims)//2] if sims else -1), "DESYNC" if "DESYNC" in log else "")')
  echo "T$t $R"
  sleep 2.2
done
