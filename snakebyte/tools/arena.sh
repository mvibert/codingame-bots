#!/bin/bash
# usage: tools/arena.sh dirA dirB [jvms=6] [gamesPerJvm=30]   (run from snakebyte/, after building into build/)
A=$1; B=$2; J=${3:-6}; G=${4:-30}
rm -f build/arena_*.log
for j in $(seq 0 $((J-1))); do java -cp build Arena "$A" "$B" "$G" $((1 + j*G/2)) > "build/arena_$j.log" & done; wait
grep -h RESULT build/arena_*.log | awk '{w+=$4; l+=$6; d+=$8; s+=$10; if ($14>ma) ma=$14; if ($16>mb) mb=$16} END {n=w+l+d; printf "A vs B: %d-%d-%d (win rate %.1f%%), avg diff %.2f, max ms after turn 1: A %d B %d\n", w, l, d, 100*(w+d/2)/n, s/n, ma, mb}'
grep -h error build/arena_*.log || true
