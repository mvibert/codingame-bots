#!/bin/bash
# usage: cgtest.sh File.java [opponent] [seed]   -> prints result line, saves log to last.log
cg() { curl -s -H "Authorization: Bearer $(cat ~/.config/codingame/token)" "$@"; }
API=https://www.codingame.com/api/v1; P=winter-challenge-2026-snakebyte
SRC=$1; OPP=${2:-boss}; SEED=$3
BODY=$(jq -n --rawfile code "$SRC" --arg opp "$OPP" --arg seed "$SEED" \
  '{language:"Java", code:$code, opponents:[$opp]} + (if $seed != "" then {game_options:("seed="+$seed)} else {} end)')
R=$(printf '%s' "$BODY" | cg -X POST "$API/puzzles/$P/test-games?wait=30" -H 'Content-Type: application/json' --data-binary @-)
ID=$(printf '%s' "$R" | jq -r '.test_game_id // empty')
while [ "$(printf '%s' "$R" | jq -r '.status // empty')" != "done" ] && [ "$(printf '%s' "$R" | jq -r '.status // empty')" != "failed" ] && [ -n "$ID" ]; do
  R=$(cg "$API/test-games/$ID?wait=30&format=json")
done
printf '%s' "$R" > last.json
printf '%s' "$R" | jq -r '.log // .' > last.log
printf '%s' "$R" | jq -r '.status' 
grep -iE 'scores|options|rank|timeout|disqualif|error' last.log | tail -6
