import java.util.*;

/**
 * SnakeByte (Winter Challenge 2026) - exact engine port + per-snake depth-limited search.
 * Engine order per turn (from the official referee): moves, eats, beheadings, falls.
 */
class Player {
    // ---------- static map ----------
    static int W, H, myId;
    static final boolean DEBUG = false;
    static boolean[] wall;
    static int[] myIds, oppIds;

    static final int[] DX = {0, 0, -1, 1}, DY = {-1, 1, 0, 0}; // UP, DOWN, LEFT, RIGHT
    static final String[] DN = {"UP", "DOWN", "LEFT", "RIGHT"};
    static final int OFF = 512;

    static int key(int x, int y) { return (x + OFF) * 1024 + (y + OFF); }
    static int kx(int k) { return k / 1024 - OFF; }
    static int ky(int k) { return k % 1024 - OFF; }
    static boolean isWall(int x, int y) { return x >= 0 && x < W && y >= 0 && y < H && wall[y * W + x]; }

    // ---------- state ----------
    static class State {
        int n;                 // number of snakes (slots)
        int[] id, owner;       // owner: 0 me, 1 opp
        boolean[] alive;
        int[][] body;          // body[i][0] = head
        int[] len;
        boolean[] apple;       // in-grid only (shared between copies until written)
        boolean appleShared;
        int apples;
        int[] lost = new int[2];

        State copy() {
            State s = new State();
            s.n = n; s.id = id; s.owner = owner;
            s.alive = alive.clone(); s.len = len.clone();
            s.body = new int[n][];
            for (int i = 0; i < n; i++) s.body[i] = Arrays.copyOf(body[i], Math.max(body[i].length, len[i] + 2));
            s.apple = apple; s.appleShared = true; appleShared = true; // copy-on-write
            s.apples = apples; s.lost = lost.clone();
            return s;
        }

        int facing(int i) {
            if (len[i] < 2) return 0;
            int dx = kx(body[i][0]) - kx(body[i][1]), dy = ky(body[i][0]) - ky(body[i][1]);
            for (int d = 0; d < 4; d++) if (DX[d] == dx && DY[d] == dy) return d;
            return 0;
        }

        boolean appleAt(int x, int y) { return x >= 0 && x < W && y >= 0 && y < H && apple[y * W + x]; }

        boolean bodyContains(int i, int k, int from) {
            for (int j = from; j < len[i]; j++) if (body[i][j] == k) return true;
            return false;
        }

        /** One full turn. dir[i] < 0 or backwards means "keep facing". */
        void step(int[] dir) {
            // moves
            for (int i = 0; i < n; i++) {
                if (!alive[i]) continue;
                int f = facing(i), d = dir[i];
                if (d < 0 || (DX[d] == -DX[f] && DY[d] == -DY[f] && len[i] >= 2)) d = f;
                int hx = kx(body[i][0]) + DX[d], hy = ky(body[i][0]) + DY[d];
                boolean eat = appleAt(hx, hy);
                if (body[i].length < len[i] + 2) body[i] = Arrays.copyOf(body[i], len[i] + 8);
                if (eat) len[i]++;
                System.arraycopy(body[i], 0, body[i], 1, len[i] - 1);
                body[i][0] = key(hx, hy);
            }
            // eats
            for (int i = 0; i < n; i++) {
                if (!alive[i]) continue;
                int hx = kx(body[i][0]), hy = ky(body[i][0]);
                if (appleAt(hx, hy)) {
                    if (appleShared) { apple = apple.clone(); appleShared = false; }
                    apple[hy * W + hx] = false; apples--; markEaten = true;
                }
            }
            // re-check: apples eaten simultaneously by several heads are removed once (handled above since
            // the second head sees the apple already removed but it already grew in the move phase).
            // beheadings
            boolean[] behead = new boolean[n];
            for (int i = 0; i < n; i++) {
                if (!alive[i]) continue;
                int h = body[i][0];
                boolean hit = isWall(kx(h), ky(h)) || bodyContains(i, h, 1);
                for (int j = 0; j < n && !hit; j++) if (j != i && alive[j] && bodyContains(j, h, 0)) hit = true;
                behead[i] = hit;
            }
            for (int i = 0; i < n; i++) {
                if (!behead[i]) continue;
                if (len[i] <= 3) { alive[i] = false; lost[owner[i]] += len[i]; }
                else { System.arraycopy(body[i], 1, body[i], 0, len[i] - 1); len[i]--; lost[owner[i]]++; }
            }
            falls();
        }
        boolean markEaten;

        void falls() {
            boolean[] grounded = new boolean[n];
            boolean fell = true;
            while (fell) {
                fell = false;
                boolean changed = true;
                while (changed) {
                    changed = false;
                    for (int i = 0; i < n; i++) {
                        if (!alive[i] || grounded[i]) continue;
                        if (isGrounded(i, grounded)) { grounded[i] = true; changed = true; }
                    }
                }
                for (int i = 0; i < n; i++) {
                    if (!alive[i] || grounded[i]) continue;
                    fell = true;
                    boolean out = true;
                    for (int j = 0; j < len[i]; j++) {
                        body[i][j] += 1; // y + 1
                        if (ky(body[i][j]) < H + 1) out = false;
                    }
                    if (out) { alive[i] = false; lost[owner[i]] += len[i]; }
                }
            }
        }

        boolean isGrounded(int i, boolean[] grounded) {
            for (int p = 0; p < len[i]; p++) {
                int x = kx(body[i][p]), y = ky(body[i][p]) + 1;
                if (isWall(x, y) || appleAt(x, y)) return true;
                int k = key(x, y);
                for (int j = 0; j < n; j++) if (j != i && alive[j] && grounded[j] && bodyContains(j, k, 0)) return true;
            }
            return false;
        }

        int total(int o) { int t = 0; for (int i = 0; i < n; i++) if (alive[i] && owner[i] == o) t += len[i]; return t; }
    }

    // ---------- search ----------
    static long deadline;
    static int[] bfsDist;
    static int[] queue;
    static boolean[] blocked;

    /** BFS distance (through free in-grid cells) from (x,y) to the nearest apple; large if none. */
    static int appleDist(State s, int hx, int hy) {
        if (s.apples == 0) return 0;
        Arrays.fill(bfsDist, -1);
        if (blocked == null) blocked = new boolean[W * H]; else Arrays.fill(blocked, false);
        for (int i = 0; i < s.n; i++) if (s.alive[i]) for (int j = 0; j < s.len[i]; j++) {
            int x = kx(s.body[i][j]), y = ky(s.body[i][j]);
            if (x >= 0 && x < W && y >= 0 && y < H) blocked[y * W + x] = true;
        }
        int qh = 0, qt = 0;
        // start from in-grid neighbours of the head (head itself may be outside)
        for (int d = 0; d < 4; d++) {
            int x = hx + DX[d], y = hy + DY[d];
            if (x < 0 || x >= W || y < 0 || y >= H) continue;
            int c = y * W + x;
            if (wall[c] || blocked[c] || bfsDist[c] >= 0) continue;
            bfsDist[c] = 1; queue[qt++] = c;
        }
        while (qh < qt) {
            int c = queue[qh++];
            if (s.apple[c]) return bfsDist[c];
            int x = c % W, y = c / W;
            for (int d = 0; d < 4; d++) {
                int nx = x + DX[d], ny = y + DY[d];
                if (nx < 0 || nx >= W || ny < 0 || ny >= H) continue;
                int nc = ny * W + nx;
                if (wall[nc] || blocked[nc] || bfsDist[nc] >= 0) continue;
                bfsDist[nc] = bfsDist[c] + 1; queue[qt++] = nc;
            }
        }
        return 200;
    }

    static double evaluate(State s, int me, int startLen, int startLost) {
        if (!s.alive[me]) return -10000;
        double v = (s.len[me] - startLen) * 100 - (s.lost[0] - startLost) * 60;
        v -= appleDist(s, kx(s.body[me][0]), ky(s.body[me][0])) * 2;
        return v;
    }

    static double dfs(State s, int me, int depth, int[] dirs, int startLen, int startLost, int t) {
        if (depth == 0 || !s.alive[me] || s.apples == 0 || (t > 1 && System.nanoTime() > deadline))
            return evaluate(s, me, startLen, startLost);
        double best = -1e18;
        int f = s.facing(me);
        for (int d = 0; d < 4; d++) {
            if (s.len[me] >= 2 && DX[d] == -DX[f] && DY[d] == -DY[f]) continue;
            State c = s.copy();
            Arrays.fill(dirs, -1);
            dirs[me] = d;
            int before = c.len[me];
            c.step(dirs);
            double v = dfs(c, me, depth - 1, dirs, startLen, startLost, t + 1);
            // eat sooner is better
            if (c.alive[me] && c.len[me] > before) v += 30.0 / (t + 1);
            if (v > best) best = v;
        }
        return best;
    }

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        myId = in.nextInt(); W = in.nextInt(); H = in.nextInt();
        wall = new boolean[W * H];
        for (int y = 0; y < H; y++) { String row = in.next(); for (int x = 0; x < W; x++) wall[y * W + x] = row.charAt(x) == '#'; }
        int per = in.nextInt();
        myIds = new int[per]; oppIds = new int[per];
        for (int i = 0; i < per; i++) myIds[i] = in.nextInt();
        for (int i = 0; i < per; i++) oppIds[i] = in.nextInt();
        if (DEBUG) {
            StringBuilder sb = new StringBuilder("INIT " + myId + " " + W + " " + H);
            for (int y = 0; y < H; y++) { sb.append(' '); for (int x = 0; x < W; x++) sb.append(wall[y * W + x] ? '#' : '.'); }
            sb.append(' ').append(per); for (int v : myIds) sb.append(' ').append(v); for (int v : oppIds) sb.append(' ').append(v);
            System.err.println(sb);
        }
        bfsDist = new int[W * H]; queue = new int[W * H];
        Set<Integer> mine = new HashSet<>();
        for (int v : myIds) mine.add(v);

        boolean first = true;
        while (true) {
            State s = new State();
            s.apple = new boolean[W * H];
            int pc = in.nextInt();
            long start = System.nanoTime(); // the clock starts when the turn's input arrives
            for (int i = 0; i < pc; i++) { int x = in.nextInt(), y = in.nextInt(); s.apple[y * W + x] = true; }
            s.apples = pc;
            int sc = in.nextInt();
            s.n = sc; s.id = new int[sc]; s.owner = new int[sc]; s.alive = new boolean[sc]; s.body = new int[sc][]; s.len = new int[sc];
            for (int i = 0; i < sc; i++) {
                s.id[i] = in.nextInt();
                String[] parts = in.next().split(":");
                s.owner[i] = mine.contains(s.id[i]) ? 0 : 1;
                s.alive[i] = true; s.len[i] = parts.length;
                s.body[i] = new int[parts.length + 8];
                for (int j = 0; j < parts.length; j++) {
                    int c = parts[j].indexOf(',');
                    s.body[i][j] = key(Integer.parseInt(parts[j].substring(0, c)), Integer.parseInt(parts[j].substring(c + 1)));
                }
            }
            if (DEBUG) {
                StringBuilder sb = new StringBuilder("T ").append(pc);
                for (int c = 0; c < W * H; c++) if (s.apple[c]) sb.append(' ').append(c % W).append(' ').append(c / W);
                sb.append(' ').append(sc);
                for (int i = 0; i < sc; i++) {
                    sb.append(' ').append(s.id[i]).append(' ');
                    for (int j = 0; j < s.len[i]; j++) { if (j > 0) sb.append(':'); sb.append(kx(s.body[i][j])).append(',').append(ky(s.body[i][j])); }
                }
                System.err.println(sb);
            }
            long budget = first ? 600_000_000L : 18_000_000L;
            first = false;

            // plan my snakes one after another; already-planned snakes move with their chosen first move
            int[] chosen = new int[sc];
            Arrays.fill(chosen, -1);
            List<Integer> my = new ArrayList<>();
            for (int i = 0; i < sc; i++) if (s.owner[i] == 0) my.add(i);
            StringBuilder out = new StringBuilder();
            for (int k = 0; k < my.size(); k++) {
                int me = my.get(k);
                long slice = (budget - (System.nanoTime() - start)) / (my.size() - k);
                deadline = System.nanoTime() + slice;
                int f = s.facing(me);
                int bestD = f;
                double bestV = -1e18;
                // iterative deepening
                for (int depth = 1; depth <= 12; depth++) {
                    double[] vals = new double[4];
                    boolean complete = true;
                    int bd = -1; double bv = -1e18;
                    for (int d = 0; d < 4; d++) {
                        if (s.len[me] >= 2 && DX[d] == -DX[f] && DY[d] == -DY[f]) continue;
                        State c = s.copy();
                        int[] dirs = chosen.clone();
                        dirs[me] = d;
                        int before = c.len[me];
                        c.step(dirs);
                        double v = dfs(c, me, depth - 1, new int[sc], before, s.lost[0], 1);
                        if (c.alive[me] && c.len[me] > before) v += 30.0;
                        if (depth > 1 && System.nanoTime() > deadline) { complete = false; break; }
                        if (v > bv) { bv = v; bd = d; }
                    }
                    if (!complete) { if (DEBUG) System.err.println("snake " + s.id[me] + " stopped at depth " + depth); break; }
                    bestD = bd; bestV = bv;
                }
                if (DEBUG) System.err.println("snake " + s.id[me] + " -> " + DN[bestD] + " v=" + bestV);
                chosen[me] = bestD;
                if (out.length() > 0) out.append(';');
                out.append(s.id[me]).append(' ').append(DN[bestD]);
            }
            if (out.length() == 0) out.append("WAIT");
            System.out.println(out);
            System.err.println("ms=" + (System.nanoTime() - start) / 1_000_000);
        }
    }
}
