import java.io.*;
import java.util.*;



/**
 * Local arena: plays two compiled bots (each a directory containing Player.class) against each other,
 * using Player.State (the engine port) as the referee. Maps follow the official GridMaker (Gold skew)
 * closely, without the "sink lowest island" step. Each seed is played twice, sides swapped.
 *
 * usage: java -cp build Arena dirA dirB [games=20] [firstSeed=1]
 */
public class Arena {
    static class GameMap {
        int w, h; boolean[] wall; List<int[]> apples = new ArrayList<>(); List<int[][]> spawns = new ArrayList<>();
    }

    static GameMap makeMap(long seed) {
        Random r = new Random(seed);
        GameMap m = new GameMap();
        int h = 10 + (int) Math.round(Math.pow(r.nextDouble(), 0.8) * 14);
        int w = Math.round(h * 1.8f); if (w % 2 != 0) w++;
        m.w = w; m.h = h; m.wall = new boolean[w * h];
        double b = 5 + r.nextDouble() * 10;
        for (int x = 0; x < w; x++) m.wall[(h - 1) * w + x] = true;
        for (int y = h - 2; y >= 0; y--) {
            double yn = (double) (h - 1 - y) / (h - 1), p = 1 / (yn + 0.1) / b;
            for (int x = 0; x < w; x++) if (r.nextDouble() < p) m.wall[y * w + x] = true;
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w / 2; x++) m.wall[y * w + (w - 1 - x)] = m.wall[y * w + x];
        // fill small air pockets
        int[] comp = new int[w * h]; Arrays.fill(comp, -1);
        for (int c = 0; c < w * h; c++) {
            if (m.wall[c] || comp[c] >= 0) continue;
            List<Integer> cells = new ArrayList<>(); Deque<Integer> q = new ArrayDeque<>(); q.add(c); comp[c] = c;
            while (!q.isEmpty()) {
                int k = q.poll(); cells.add(k);
                for (int n : neigh(k, w, h)) if (!m.wall[n] && comp[n] < 0) { comp[n] = c; q.add(n); }
            }
            if (cells.size() < 10) for (int k : cells) m.wall[k] = true;
        }
        // remove dead ends (3+ wall neighbours)
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int c = 0; c < w * h; c++) {
                if (m.wall[c]) continue;
                List<Integer> nw = new ArrayList<>();
                for (int n : neigh(c, w, h)) if (m.wall[n] && n / w <= c / w) nw.add(n);
                int cnt = 0; for (int n : neigh(c, w, h)) if (m.wall[n]) cnt++;
                if (cnt >= 3 && !nw.isEmpty()) {
                    int d = nw.get(r.nextInt(nw.size()));
                    m.wall[d] = false; m.wall[(d / w) * w + (w - 1 - d % w)] = false; changed = true;
                }
            }
        }
        Set<Integer> apples = new LinkedHashSet<>();
        for (int y = 0; y < h; y++) for (int x = 0; x < w / 2; x++)
            if (!m.wall[y * w + x] && r.nextDouble() < 0.025) { apples.add(y * w + x); apples.add(y * w + w - 1 - x); }
        if (apples.size() < 8) {
            apples.clear();
            List<Integer> free = new ArrayList<>(); for (int c = 0; c < w * h; c++) if (!m.wall[c]) free.add(c);
            Collections.shuffle(free, r);
            int min = Math.max(4, (int) (0.025 * free.size()));
            for (int c : free) { if (apples.size() >= min * 2) break; apples.add(c); apples.add((c / w) * w + w - 1 - c % w); }
        }
        // spawns
        List<Integer> pot = new ArrayList<>();
        for (int c = 0; c < w * h; c++) if (m.wall[c] && c / w >= 3 && !m.wall[c - w] && !m.wall[c - 2 * w] && !m.wall[c - 3 * w]) pot.add(c);
        Collections.shuffle(pot, r);
        int want = h <= 10 ? 2 : h <= 15 ? 3 : 4;
        Set<Integer> spawnCells = new HashSet<>();
        for (int c : pot) {
            if (want == 0) break;
            int x = c % w, y = c / w;
            if (x == w / 2 - 1 || x == w / 2) continue;
            boolean close = false;
            for (int i = 1; i <= 3 && !close; i++) for (int dx = -1; dx <= 1 && !close; dx++) for (int dy = -1; dy <= 1; dy++) {
                int nx = x + dx, ny = y - i + dy;
                if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
                if (spawnCells.contains(ny * w + nx) || spawnCells.contains(ny * w + w - 1 - nx)) { close = true; break; }
            }
            if (close) continue;
            int[][] sp = new int[3][];
            for (int i = 1; i <= 3; i++) { int k = (y - i) * w + x; spawnCells.add(k); apples.remove(k); apples.remove((y - i) * w + w - 1 - x); }
            for (int i = 0; i < 3; i++) sp[i] = new int[]{x, y - 3 + i}; // head on top
            m.spawns.add(sp); want--;
        }
        for (int a : apples) m.apples.add(new int[]{a % w, a / w});
        return m;
    }

    static List<Integer> neigh(int c, int w, int h) {
        List<Integer> l = new ArrayList<>(4); int x = c % w, y = c / w;
        if (x > 0) l.add(c - 1); if (x < w - 1) l.add(c + 1); if (y > 0) l.add(c - w); if (y < h - 1) l.add(c + w);
        return l;
    }

    static class Bot {
        Process p; BufferedWriter in; BufferedReader out; long maxMs;
        Bot(String dir) throws IOException {
            p = new ProcessBuilder("java", "-Xss64m", "-cp", dir, "Player").redirectError(ProcessBuilder.Redirect.DISCARD).start();
            in = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
            out = new BufferedReader(new InputStreamReader(p.getInputStream()));
        }
        void send(List<String> lines) throws IOException { for (String l : lines) { in.write(l); in.write('\n'); } in.flush(); }
        boolean firstRead = true;
        String read() throws IOException { long t = System.nanoTime(); String l = out.readLine(); long ms = (System.nanoTime() - t) / 1_000_000; if (!firstRead) { maxMs = Math.max(maxMs, ms); if (ms > 50) slow++; } firstRead = false; return l; }
        int slow;
        void kill() { p.destroyForcibly(); }
    }

    /** returns {score0, score1, losses0, losses1, maxMs0, maxMs1} */
    static int[] play(GameMap m, String dir0, String dir1) throws Exception {
        Player.W = m.w; Player.H = m.h; Player.wall = m.wall;
        int per = m.spawns.size(), n = 2 * per;
        Player.State s = new Player.State();
        s.n = n; s.id = new int[n]; s.owner = new int[n]; s.alive = new boolean[n]; s.body = new int[n][]; s.len = new int[n];
        for (int pl = 0; pl < 2; pl++) for (int k = 0; k < per; k++) {
            int i = pl * per + k; s.id[i] = i; s.owner[i] = pl; s.alive[i] = true; s.len[i] = 3; s.body[i] = new int[16];
            for (int j = 0; j < 3; j++) { int[] c = m.spawns.get(k)[j]; int x = pl == 0 ? c[0] : m.w - 1 - c[0]; s.body[i][j] = Player.key(x, c[1]); }
        }
        s.apple = new boolean[m.w * m.h];
        for (int[] a : m.apples) s.apple[a[1] * m.w + a[0]] = true;
        s.apples = m.apples.size();
        Bot[] bots = {new Bot(dir0), new Bot(dir1)};
        try {
            for (int pl = 0; pl < 2; pl++) {
                List<String> l = new ArrayList<>();
                l.add("" + pl); l.add("" + m.w); l.add("" + m.h);
                for (int y = 0; y < m.h; y++) { StringBuilder b = new StringBuilder(); for (int x = 0; x < m.w; x++) b.append(m.wall[y * m.w + x] ? '#' : '.'); l.add(b.toString()); }
                l.add("" + per);
                for (int k = 0; k < per; k++) l.add("" + (pl * per + k));
                for (int k = 0; k < per; k++) l.add("" + ((1 - pl) * per + k));
                bots[pl].send(l);
            }
            for (int turn = 0; turn < 200; turn++) {
                List<String> frame = new ArrayList<>();
                frame.add("" + s.apples);
                for (int c = 0; c < m.w * m.h; c++) if (s.apple[c]) frame.add((c % m.w) + " " + (c / m.w));
                int live = 0; for (int i = 0; i < n; i++) if (s.alive[i]) live++;
                frame.add("" + live);
                for (int i = 0; i < n; i++) if (s.alive[i]) {
                    StringBuilder b = new StringBuilder().append(i).append(' ');
                    for (int j = 0; j < s.len[i]; j++) { if (j > 0) b.append(':'); b.append(Player.kx(s.body[i][j])).append(',').append(Player.ky(s.body[i][j])); }
                    frame.add(b.toString());
                }
                bots[0].send(frame); bots[1].send(frame);
                int[] dirs = new int[n]; Arrays.fill(dirs, -1);
                for (int pl = 0; pl < 2; pl++) {
                    String line = bots[pl].read();
                    if (line == null) throw new RuntimeException("bot " + pl + " crashed");
                    for (String cmd : line.split(";")) {
                        String[] c = cmd.trim().split(" ");
                        if (c.length < 2) continue;
                        int id = Integer.parseInt(c[0]), d = Arrays.asList(Player.DN).indexOf(c[1]);
                        if (id / per == pl && s.alive[id]) dirs[id] = d;
                    }
                }
                s.step(dirs);
                boolean dead0 = true, dead1 = true;
                for (int i = 0; i < n; i++) if (s.alive[i]) { if (s.owner[i] == 0) dead0 = false; else dead1 = false; }
                if (s.apples == 0 || dead0 || dead1) break;
            }
        } finally { bots[0].kill(); bots[1].kill(); }
        if (bots[0].slow + bots[1].slow > 0) System.out.println("turns over 50 ms: " + bots[0].slow + " / " + bots[1].slow);
        return new int[]{s.total(0), s.total(1), s.lost[0], s.lost[1], (int) bots[0].maxMs, (int) bots[1].maxMs};
    }

    public static void main(String[] a) throws Exception {
        String A = a[0], B = a[1];
        int games = a.length > 2 ? Integer.parseInt(a[2]) : 20;
        long seed0 = a.length > 3 ? Long.parseLong(a[3]) : 1;
        // Player.State keeps the map in statics: one JVM plays its games one after another.
        // For parallelism, run several JVMs on disjoint seed ranges.
        int win = 0, loss = 0, draw = 0, diff = 0, maxA = 0, maxB = 0;
        for (int g = 0; g < games; g++) {
            long seed = seed0 + g / 2; boolean swap = g % 2 == 1;
            try {
                int[] r = play(makeMap(seed), swap ? B : A, swap ? A : B);
                int sa = swap ? r[1] : r[0], sb = swap ? r[0] : r[1], la = swap ? r[3] : r[2], lb = swap ? r[2] : r[3];
                int cmp = sa != sb ? Integer.compare(sa, sb) : Integer.compare(lb, la);
                if (cmp > 0) win++; else if (cmp < 0) loss++; else draw++;
                diff += sa - sb;
                maxA = Math.max(maxA, swap ? r[5] : r[4]); maxB = Math.max(maxB, swap ? r[4] : r[5]);
                System.out.printf("seed %d %s  A %d (lost %d)  B %d (lost %d)%n", seed, swap ? "B-A" : "A-B", sa, la, sb, lb);
            } catch (Exception e) { System.out.println("seed " + seed + " error: " + e); }
        }
        System.out.printf("RESULT A wins %d, losses %d, draws %d, diff %d, max ms A %d B %d%n", win, loss, draw, diff, maxA, maxB);
    }
}
