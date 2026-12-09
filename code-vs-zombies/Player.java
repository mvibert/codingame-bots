import java.util.*;

/** Exact Code vs Zombies engine. */
class Game {
    static final int[] FIB = new int[200];
    static {
        FIB[1] = 1; FIB[2] = 2;
        for (int i = 3; i < 200; i++) FIB[i] = (int) Math.min(Integer.MAX_VALUE, (long) FIB[i - 1] + FIB[i - 2]);
    }

    int ax, ay;
    int hn, zn;
    int[] hx, hy, zx, zy;
    int[] hid, zid;
    boolean[] hAlive, zAlive;
    int humans, zombies;
    long score;
    boolean over;

    Game copy() {
        Game g = new Game();
        g.ax = ax; g.ay = ay; g.hn = hn; g.zn = zn;
        g.hx = hx.clone(); g.hy = hy.clone(); g.zx = zx.clone(); g.zy = zy.clone();
        g.hid = hid; g.zid = zid;
        g.hAlive = hAlive.clone(); g.zAlive = zAlive.clone();
        g.humans = humans; g.zombies = zombies; g.score = score; g.over = over;
        return g;
    }

    void copyFrom(Game o) {
        ax = o.ax; ay = o.ay; hn = o.hn; zn = o.zn;
        System.arraycopy(o.hx, 0, hx, 0, hn); System.arraycopy(o.hy, 0, hy, 0, hn);
        System.arraycopy(o.zx, 0, zx, 0, zn); System.arraycopy(o.zy, 0, zy, 0, zn);
        System.arraycopy(o.hAlive, 0, hAlive, 0, hn); System.arraycopy(o.zAlive, 0, zAlive, 0, zn);
        hid = o.hid; zid = o.zid;
        humans = o.humans; zombies = o.zombies; score = o.score; over = o.over;
    }

    /** Index of the zombie's target: -1 for Ash, else human index. */
    int zombieTarget(int z) {
        long best = d2(zx[z], zy[z], ax, ay);
        int t = -1;
        for (int h = 0; h < hn; h++) {
            if (!hAlive[h]) continue;
            long d = d2(zx[z], zy[z], hx[h], hy[h]);
            if (d < best) { best = d; t = h; }
        }
        return t;
    }

    static long d2(int x1, int y1, int x2, int y2) {
        long dx = x1 - x2, dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    /** Where every alive zombie will be after the zombie phase of this turn. */
    void nextZombies(int[] nx, int[] ny) {
        for (int z = 0; z < zn; z++) {
            if (!zAlive[z]) continue;
            int t = zombieTarget(z);
            int px = t < 0 ? ax : hx[t], py = t < 0 ? ay : hy[t];
            long d2 = d2(zx[z], zy[z], px, py);
            if (d2 <= 400L * 400L) { nx[z] = px; ny[z] = py; }
            else {
                double d = Math.sqrt(d2);
                nx[z] = (int) Math.floor(zx[z] + (px - zx[z]) * 400.0 / d);
                ny[z] = (int) Math.floor(zy[z] + (py - zy[z]) * 400.0 / d);
            }
        }
    }

    /** Ash's position after moving towards (tx, ty). Result in out[0], out[1]. */
    void ashMove(int tx, int ty, int[] out) {
        long da = d2(ax, ay, tx, ty);
        if (da <= 1000L * 1000L) { out[0] = tx; out[1] = ty; return; }
        double d = Math.sqrt(da);
        out[0] = (int) Math.floor(ax + (tx - ax) * 1000.0 / d);
        out[1] = (int) Math.floor(ay + (ty - ay) * 1000.0 / d);
    }

    /** Plays one turn with Ash moving towards (tx, ty). Returns the points of the turn. */
    long step(int tx, int ty) {
        // 1. zombies move
        for (int z = 0; z < zn; z++) {
            if (!zAlive[z]) continue;
            int t = zombieTarget(z);
            int px = t < 0 ? ax : hx[t], py = t < 0 ? ay : hy[t];
            long d2 = d2(zx[z], zy[z], px, py);
            if (d2 <= 400L * 400L) { zx[z] = px; zy[z] = py; }
            else {
                double d = Math.sqrt(d2);
                zx[z] = (int) Math.floor(zx[z] + (px - zx[z]) * 400.0 / d);
                zy[z] = (int) Math.floor(zy[z] + (py - zy[z]) * 400.0 / d);
            }
        }
        // 2. Ash moves
        long da = d2(ax, ay, tx, ty);
        if (da <= 1000L * 1000L) { ax = tx; ay = ty; }
        else {
            double d = Math.sqrt(da);
            int nx = (int) Math.floor(ax + (tx - ax) * 1000.0 / d);
            int ny = (int) Math.floor(ay + (ty - ay) * 1000.0 / d);
            ax = nx; ay = ny;
        }
        // 3. Ash shoots
        long pts = 0;
        int kills = 0;
        long base = 10L * humans * humans;
        for (int z = 0; z < zn; z++) {
            if (!zAlive[z]) continue;
            if (d2(zx[z], zy[z], ax, ay) <= 2000L * 2000L) {
                zAlive[z] = false; zombies--; kills++;
                pts += base * FIB[Math.min(kills, 199)];
            }
        }
        // 4. zombies eat
        for (int z = 0; z < zn; z++) {
            if (!zAlive[z]) continue;
            for (int h = 0; h < hn; h++)
                if (hAlive[h] && hx[h] == zx[z] && hy[h] == zy[z]) { hAlive[h] = false; humans--; }
        }
        score += pts;
        if (humans == 0) { over = true; score = 0; }
        else if (zombies == 0) over = true;
        return pts;
    }
}

class Player {
    static final long BUDGET_NS = 80_000_000L;
    static final Random rnd = new Random(System.getenv("SEED") != null ? Long.parseLong(System.getenv("SEED")) : 7);

    static Game cur;
    static int[] bestPlanX = new int[0], bestPlanY = new int[0];
    static long bestScore = -1;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        boolean first = true;
        Game predicted = null;
        while (true) {
            Game g = new Game();
            g.ax = in.nextInt(); g.ay = in.nextInt();
            g.hn = in.nextInt();
            g.hx = new int[g.hn]; g.hy = new int[g.hn]; g.hid = new int[g.hn]; g.hAlive = new boolean[g.hn];
            for (int i = 0; i < g.hn; i++) { g.hid[i] = in.nextInt(); g.hx[i] = in.nextInt(); g.hy[i] = in.nextInt(); g.hAlive[i] = true; }
            g.zn = in.nextInt();
            g.zx = new int[g.zn]; g.zy = new int[g.zn]; g.zid = new int[g.zn]; g.zAlive = new boolean[g.zn];
            for (int i = 0; i < g.zn; i++) {
                g.zid[i] = in.nextInt(); g.zx[i] = in.nextInt(); g.zy[i] = in.nextInt(); in.nextInt(); in.nextInt();
                g.zAlive[i] = true;
            }
            g.humans = g.hn; g.zombies = g.zn;
            long start = System.nanoTime();

            if (!first && !matches(predicted, g)) {
                System.err.println("DESYNC: replanning");
                bestPlanX = new int[0]; bestPlanY = new int[0]; bestScore = -1;
            }
            first = false;
            cur = g;

            // re-evaluate the kept plan from the new state
            if (bestPlanX.length > 0) bestScore = evalPlan(bestPlanX, bestPlanY);

            int sims = 0;
            int[] px = new int[400], py = new int[400];
            Game sim = g.copy();
            while (System.nanoTime() - start < BUDGET_NS) {
                sim.copyFrom(g);
                int len = randomPlay(sim, px, py);
                sims++;
                long sc = sim.score;
                if (sc > bestScore || (sc == bestScore && len < bestPlanX.length)) {
                    bestScore = sc;
                    bestPlanX = Arrays.copyOf(px, len); bestPlanY = Arrays.copyOf(py, len);
                }
            }

            int tx, ty;
            if (bestPlanX.length > 0) { tx = bestPlanX[0]; ty = bestPlanY[0]; }
            else { tx = g.ax; ty = g.ay; }
            System.err.println("sims=" + sims + " best=" + bestScore + " plan=" + bestPlanX.length);

            predicted = g.copy();
            predicted.step(tx, ty);
            if (bestPlanX.length > 0) {
                bestPlanX = Arrays.copyOfRange(bestPlanX, 1, bestPlanX.length);
                bestPlanY = Arrays.copyOfRange(bestPlanY, 1, bestPlanY.length);
            }
            System.out.println(tx + " " + ty);
        }
    }

    /** Compares the predicted state with the one read (alive entities by id and position). */
    static boolean matches(Game p, Game g) {
        if (p.ax != g.ax || p.ay != g.ay || p.humans != g.hn || p.zombies != g.zn) return false;
        int k = 0;
        for (int i = 0; i < p.zn; i++) {
            if (!p.zAlive[i]) continue;
            if (p.zid[i] != g.zid[k] || p.zx[i] != g.zx[k] || p.zy[i] != g.zy[k]) return false;
            k++;
        }
        return true;
    }

    static long evalPlan(int[] px, int[] py) {
        Game s = cur.copy();
        for (int i = 0; i < px.length && !s.over; i++) s.step(px[i], py[i]);
        if (!s.over) return -1;
        return s.score;
    }

    /**
     * One random playout. Optionally replays a prefix of the best plan (mutation), then a few
     * random waypoints (random point, a human, or staying still), each held a few turns, then
     * chases zombies (random or nearest) aiming at their next position. Returns the plan length.
     */
    static int randomPlay(Game s, int[] px, int[] py) {
        int n = 0;
        if (bestPlanX.length > 0 && rnd.nextInt(2) == 0) {
            int keep = rnd.nextInt(bestPlanX.length);
            for (; n < keep && !s.over; n++) { px[n] = bestPlanX[n]; py[n] = bestPlanY[n]; s.step(px[n], py[n]); }
        }
        int waypoints = rnd.nextInt(4) == 0 ? 0 : 1 + rnd.nextInt(rnd.nextBoolean() ? 6 : 16);
        for (int w = 0; w < waypoints && !s.over; w++) {
            int kind = rnd.nextInt(5), tx, ty;
            if (kind == 0) { tx = rnd.nextInt(16000); ty = rnd.nextInt(9000); }
            else if (kind == 1) { // one step in a random direction
                double a = rnd.nextDouble() * 2 * Math.PI;
                tx = Math.max(0, Math.min(15999, s.ax + (int) (1000 * Math.cos(a))));
                ty = Math.max(0, Math.min(8999, s.ay + (int) (1000 * Math.sin(a))));
                px[n] = tx; py[n] = ty; s.step(tx, ty); n++;
                continue;
            }
            else if (kind == 4) { int h = threatenedHuman(s); tx = s.hx[h]; ty = s.hy[h]; }
            else if (kind == 2) { int h = randomAliveHuman(s); tx = s.hx[h]; ty = s.hy[h]; }
            else { tx = s.ax; ty = s.ay; }
            int hold = 1 + rnd.nextInt(rnd.nextBoolean() ? 3 : 8);
            for (int k = 0; k < hold && !s.over && n < px.length; k++) { px[n] = tx; py[n] = ty; s.step(tx, ty); n++; }
        }
        // kite phase: attract zombies without shooting, strike when a single shot kills enough
        if (rnd.nextInt(3) != 0) {
            int kiteTurns = rnd.nextInt(60);
            int threshold = 2 + (int) (Math.sqrt(rnd.nextDouble()) * s.zombies);
            boolean rescue = false; // rescue-first tested: lowers the score (breaks combos)
            safeMode = RESCUE_ONLY ? 1 : rnd.nextInt(2); // 0: lure-aware, 1: old behaviour
            for (int k = 0; k < kiteTurns && !s.over && n < px.length; k++) {
                if (!candidates(s)) break;
                int pick = -1;
                if (rescue && bestSaveIdx >= 0) pick = bestSaveIdx;
                else if (bestKills >= threshold || bestKills >= s.zombies) pick = bestKillIdx;
                else if (safeCount > 0) pick = safeIdx[pickSafe(safeMode == 1 ? rnd.nextInt(3) == 0 : false)];
                else pick = bestKillIdx;
                px[n] = cX[pick]; py[n] = cY[pick]; s.step(cX[pick], cY[pick]); n++;
                if (cKills[pick] > 0 && pick != bestSaveIdx) break;
                if (cKills[pick] > 0 && pick == bestSaveIdx && cKills[pick] >= threshold) break;
            }
        }
        boolean greedy = rnd.nextInt(3) != 0; // prefer the shot that kills the most
        int mode = rnd.nextInt(3); // 0 random, 1 nearest to Ash, 2 most threatening
        int target = -1;
        while (!s.over && n < px.length) {
            if (greedy && candidates(s) && bestKills >= 2) {
                px[n] = cX[bestKillIdx]; py[n] = cY[bestKillIdx]; s.step(px[n], py[n]); n++;
                continue;
            }
            if (target < 0 || !s.zAlive[target]) target = mode == 0 ? randomAliveZombie(s) : mode == 1 ? nearestZombie(s) : threateningZombie(s);
            int t = s.zombieTarget(target);
            int hx = t < 0 ? s.ax : s.hx[t], hy = t < 0 ? s.ay : s.hy[t];
            long d2 = Game.d2(s.zx[target], s.zy[target], hx, hy);
            int nx, ny;
            if (d2 <= 160000L) { nx = hx; ny = hy; }
            else {
                double d = Math.sqrt(d2);
                nx = (int) Math.floor(s.zx[target] + (hx - s.zx[target]) * 400.0 / d);
                ny = (int) Math.floor(s.zy[target] + (hy - s.zy[target]) * 400.0 / d);
            }
            px[n] = nx; py[n] = ny; s.step(nx, ny); n++;
        }
        if (!s.over) s.score = -1;
        return n;
    }

    static final int MAXC = 16 + 1 + 100;
    static int[] cX = new int[MAXC], cY = new int[MAXC], cKills = new int[MAXC], cDist = new int[MAXC], cLure = new int[MAXC], cSaved = new int[MAXC];
    static long[] zHum = new long[100]; static boolean[] zEat = new boolean[100];
    static int eaters, bestSaveIdx, bestSaved;
    static int[] safeIdx = new int[MAXC];
    static int nc, safeCount, bestKills, bestKillIdx;
    static int[] znx = new int[100], zny = new int[100], tmp = new int[2];
    static final double[] DX = new double[16], DY = new double[16];
    static { for (int i = 0; i < 16; i++) { DX[i] = Math.cos(i * Math.PI / 8); DY[i] = Math.sin(i * Math.PI / 8); } }

    /** Builds Ash's candidate moves (16 directions, stay, each zombie's next position) with their kill counts. */
    static boolean candidates(Game s) {
        if (s.over) return false;
        s.nextZombies(znx, zny);
        nc = 0;
        for (int i = 0; i < 16; i++) {
            int tx = s.ax + (int) (1000 * DX[i]), ty = s.ay + (int) (1000 * DY[i]);
            if (tx < 0 || tx > 15999 || ty < 0 || ty > 8999) continue;
            cX[nc] = tx; cY[nc] = ty; nc++;
        }
        cX[nc] = s.ax; cY[nc] = s.ay; nc++;
        for (int z = 0; z < s.zn; z++) if (s.zAlive[z]) { cX[nc] = znx[z]; cY[nc] = zny[z]; nc++; }
        // per zombie (after its move): squared distance to its nearest human, and whether it eats this turn
        eaters = 0;
        for (int z = 0; z < s.zn; z++) {
            if (!s.zAlive[z]) continue;
            long best = Long.MAX_VALUE;
            for (int h = 0; h < s.hn; h++) if (s.hAlive[h]) best = Math.min(best, Game.d2(znx[z], zny[z], s.hx[h], s.hy[h]));
            zHum[z] = best; zEat[z] = best == 0; if (zEat[z]) eaters++;
        }
        safeCount = 0; bestKills = -1; bestKillIdx = 0; bestSaved = 0; bestSaveIdx = -1;
        for (int c = 0; c < nc; c++) {
            s.ashMove(cX[c], cY[c], tmp);
            int kills = 0, lure = 0, saved = 0; long minD = Long.MAX_VALUE;
            for (int z = 0; z < s.zn; z++) {
                if (!s.zAlive[z]) continue;
                long d = Game.d2(znx[z], zny[z], tmp[0], tmp[1]);
                if (d <= 4_000_000L) { kills++; if (zEat[z]) saved++; }
                else if (d < zHum[z]) lure++;
                if (d < minD) minD = d;
            }
            cKills[c] = kills; cLure[c] = lure; cSaved[c] = saved; cDist[c] = (int) Math.min(Integer.MAX_VALUE, Math.sqrt(minD));
            if (kills == 0) safeIdx[safeCount++] = c;
            if (kills > bestKills) { bestKills = kills; bestKillIdx = c; }
            if (saved > bestSaved || (saved == bestSaved && saved > 0 && kills > cKills[bestSaveIdx])) { bestSaved = saved; bestSaveIdx = c; }
        }
        return true;
    }

    /** Picks a safe (no-kill) move: random, or the one staying closest to the zombies (luring them). */
    static int safeMode;
    static boolean RESCUE_ONLY = System.getenv("RESCUE_ONLY") != null;
    static int pickSafe(boolean random) {
        if (random) return rnd.nextInt(safeCount);
        int b = 0;
        if (safeMode == 0) { // most zombies lured towards Ash, then closest
            for (int i = 1; i < safeCount; i++) {
                int ci = safeIdx[i], cb = safeIdx[b];
                if (cLure[ci] > cLure[cb] || (cLure[ci] == cLure[cb] && cDist[ci] < cDist[cb])) b = i;
            }
            return b;
        }
        for (int i = 1; i < safeCount; i++) if (cDist[safeIdx[i]] < cDist[safeIdx[b]]) b = i;
        return b;
    }

    static int nearestZombie(Game s) {
        long best = Long.MAX_VALUE; int b = -1;
        for (int z = 0; z < s.zn; z++) if (s.zAlive[z]) { long d = Game.d2(s.zx[z], s.zy[z], s.ax, s.ay); if (d < best) { best = d; b = z; } }
        return b;
    }

    /** Human with the closest zombie (relative to Ash's ability to reach it). */
    static int threatenedHuman(Game s) {
        long best = Long.MAX_VALUE; int b = randomAliveHuman(s);
        for (int h = 0; h < s.hn; h++) {
            if (!s.hAlive[h]) continue;
            for (int z = 0; z < s.zn; z++) if (s.zAlive[z]) {
                long d = Game.d2(s.zx[z], s.zy[z], s.hx[h], s.hy[h]);
                if (d < best) { best = d; b = h; }
            }
        }
        return b;
    }

    /** Zombie closest to the human it targets (not Ash). */
    static int threateningZombie(Game s) {
        long best = Long.MAX_VALUE; int b = -1;
        for (int z = 0; z < s.zn; z++) {
            if (!s.zAlive[z]) continue;
            int t = s.zombieTarget(z);
            long d = t < 0 ? Long.MAX_VALUE - 1 : Game.d2(s.zx[z], s.zy[z], s.hx[t], s.hy[t]);
            if (d < best) { best = d; b = z; }
        }
        return b;
    }

    static int randomAliveHuman(Game s) {
        int k = rnd.nextInt(s.humans), i = 0;
        for (int h = 0; h < s.hn; h++) if (s.hAlive[h]) { if (i == k) return h; i++; }
        return 0;
    }

    static int randomAliveZombie(Game s) {
        int k = rnd.nextInt(s.zombies), i = 0;
        for (int z = 0; z < s.zn; z++) if (s.zAlive[z]) { if (i == k) return z; i++; }
        return -1;
    }
}
