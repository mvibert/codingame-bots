import math, subprocess, sys, time

MAPS = {
 1: ("0 100 1000 500 1500 1500 3000 1000 4000 150 5500 150 6999 800", "2500 2700 0 0 550 0 0"),
 2: ("0 100 1000 500 1500 100 3000 100 3500 500 3700 200 5000 1500 5800 300 6000 1000 6999 2000", "6500 2800 -100 0 600 90 0"),
 3: ("0 100 1000 500 1500 1500 3000 1000 4000 150 5500 150 6999 800", "6500 2800 -90 0 750 90 0"),
 4: ("0 1000 300 1500 350 1400 500 2000 800 1800 1000 2500 1200 2100 1500 2400 2000 1000 2200 500 2500 100 2900 800 3000 500 3200 1000 3500 2000 3800 800 4000 200 5000 200 5500 1500 6999 2800", "500 2700 100 0 800 -90 0"),
 5: ("0 1000 300 1500 350 1400 500 2100 1500 2100 2000 200 2500 500 2900 300 3000 200 3200 1000 3500 500 3800 800 4000 200 4200 800 4800 600 5000 1200 5500 900 6000 500 6500 300 6999 500", "6500 2700 -50 0 1000 90 0"),
}

def rnd(v):
    return int(math.floor(v + 0.5))

def run(tc, jar_dir):
    surf = list(map(int, MAPS[tc][0].split()))
    pts = [(surf[i], surf[i + 1]) for i in range(0, len(surf), 2)]
    x, y, vx, vy, f, r, p = map(int, MAPS[tc][1].split())
    x, y, vx, vy = float(x), float(y), float(vx), float(vy)
    proc = subprocess.Popen(["java", "-cp", jar_dir, "Player"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                            stderr=subprocess.DEVNULL, text=True, bufsize=1)
    proc.stdin.write(f"{len(pts)}\n" + "".join(f"{a} {b}\n" for a, b in pts))
    maxt = 0
    def ground(px):
        for (ax, ay), (bx, by) in zip(pts, pts[1:]):
            if ax <= px <= bx:
                return ay + (by - ay) * (px - ax) / (bx - ax), ay == by
        return 0, False
    for turn in range(1000):
        proc.stdin.write(f"{rnd(x)} {rnd(y)} {rnd(vx)} {rnd(vy)} {f} {r} {p}\n"); proc.stdin.flush()
        t0 = time.time(); line = proc.stdout.readline(); dt = time.time() - t0
        if turn > 0: maxt = max(maxt, dt)
        tr, tp = map(int, line.split())
        r += max(-15, min(15, tr - r)); r = max(-90, min(90, r))
        p += max(-1, min(1, tp - p)); p = max(0, min(4, p))
        if p > f: p = f
        f -= p
        rad = math.radians(r)
        ax, ay = -p * math.sin(rad), p * math.cos(rad) - 3.711
        nx, ny = x + vx + ax / 2, y + vy + ay / 2
        vx += ax; vy += ay
        if nx < 0 or nx >= 7000 or ny >= 3000:
            proc.kill(); return f"T{tc}: OUT of map turn {turn}"
        gy, flat = ground(nx)
        lo, hi = min(x, nx), max(x, nx)
        clip = any(lo < vx_ < hi and y + (ny - y) * (vx_ - x) / (nx - x) <= vy_ for vx_, vy_ in pts)
        if clip:
            flat = False
        if ny <= gy or ny < 0 or clip:
            proc.kill()
            ok = flat and r == 0 and abs(vy) <= 40 and abs(vx) <= 20
            return (f"T{tc}: {'LANDED' if ok else 'CRASH'} turn {turn} fuel={f} x={nx:.0f} vx={vx:.2f} vy={vy:.2f} r={r} "
                    f"flat={flat} max_turn_time={maxt*1000:.0f}ms"), (f if ok else 0)
        x, y = nx, ny
    proc.kill(); return f"T{tc}: timeout"

if __name__ == "__main__":
    tot = 0
    for tc in map(int, sys.argv[2:] or [1, 2, 3, 4, 5]):
        res = run(tc, sys.argv[1])
        if isinstance(res, tuple): print(res[0]); tot += res[1]
        else: print(res)
    print("TOTAL fuel", tot)
