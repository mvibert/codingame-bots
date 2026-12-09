import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Local referee: plays Player (subprocess) on the dumped test states, using the same engine. */
public class Referee {
    static Game parse(String line) {
        Scanner s = new Scanner(line);
        s.next(); // S
        Game g = new Game();
        g.ax = s.nextInt(); g.ay = s.nextInt();
        s.next(); g.hn = s.nextInt();
        g.hx = new int[g.hn]; g.hy = new int[g.hn]; g.hid = new int[g.hn]; g.hAlive = new boolean[g.hn];
        for (int i = 0; i < g.hn; i++) { g.hid[i] = s.nextInt(); g.hx[i] = s.nextInt(); g.hy[i] = s.nextInt(); g.hAlive[i] = true; }
        s.next(); g.zn = s.nextInt();
        g.zx = new int[g.zn]; g.zy = new int[g.zn]; g.zid = new int[g.zn]; g.zAlive = new boolean[g.zn];
        for (int i = 0; i < g.zn; i++) { g.zid[i] = s.nextInt(); g.zx[i] = s.nextInt(); g.zy[i] = s.nextInt(); s.nextInt(); s.nextInt(); g.zAlive[i] = true; }
        g.humans = g.hn; g.zombies = g.zn;
        return g;
    }

    static String input(Game g) {
        StringBuilder sb = new StringBuilder();
        sb.append(g.ax).append(' ').append(g.ay).append('\n').append(g.humans).append('\n');
        for (int i = 0; i < g.hn; i++) if (g.hAlive[i]) sb.append(g.hid[i]).append(' ').append(g.hx[i]).append(' ').append(g.hy[i]).append('\n');
        sb.append(g.zombies).append('\n');
        for (int i = 0; i < g.zn; i++) if (g.zAlive[i]) {
            int t = g.zombieTarget(i);
            int px = t < 0 ? g.ax : g.hx[t], py = t < 0 ? g.ay : g.hy[t];
            long d2 = Game.d2(g.zx[i], g.zy[i], px, py);
            int nx, ny;
            if (d2 <= 160000L) { nx = px; ny = py; } else {
                double d = Math.sqrt(d2);
                nx = (int) Math.floor(g.zx[i] + (px - g.zx[i]) * 400.0 / d);
                ny = (int) Math.floor(g.zy[i] + (py - g.zy[i]) * 400.0 / d);
            }
            sb.append(g.zid[i]).append(' ').append(g.zx[i]).append(' ').append(g.zy[i]).append(' ').append(nx).append(' ').append(ny).append('\n');
        }
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        if (mode.equals("check")) { // engine check against CodinGame logs (Ash stays still)
            int bad = 0, n = 0;
            for (int t = 1; t <= 21; t++) {
                List<String> L = Files.readAllLines(Paths.get("states_full_" + t + ".txt"));
                for (int k = 0; k + 1 < L.size(); k++) {
                    Game g = parse(L.get(k));
                    g.step(g.ax, g.ay);
                    String exp = L.get(k + 1).trim();
                    Game e = parse(exp);
                    String got = input(g).split("\n", 2)[0];
                    // compare alive zombies positions
                    StringBuilder a = new StringBuilder(), b = new StringBuilder();
                    for (int i = 0; i < g.zn; i++) if (g.zAlive[i]) a.append(g.zid[i]).append(':').append(g.zx[i]).append(',').append(g.zy[i]).append(' ');
                    for (int i = 0; i < e.zn; i++) b.append(e.zid[i]).append(':').append(e.zx[i]).append(',').append(e.zy[i]).append(' ');
                    n++;
                    if (!a.toString().equals(b.toString()) || g.humans != e.hn) { bad++; System.out.println("T" + t + " turn " + k + "\n got " + a + " h=" + g.humans + "\n exp " + b + " h=" + e.hn); }
                }
            }
            System.out.println("checked " + n + " transitions, mismatches " + bad);
            return;
        }
        // play mode: Referee play <classpath> [tests...]
        String cp = args[1];
        List<String> states = Files.readAllLines(Paths.get("states.txt"));
        long total = 0;
        List<Integer> tests = new ArrayList<>();
        for (int i = 2; i < args.length; i++) tests.add(Integer.parseInt(args[i]));
        if (tests.isEmpty()) for (int i = 1; i <= 21; i++) tests.add(i);
        for (int t : tests) {
            String line = states.get(t - 1);
            Game g = parse(line.substring(line.indexOf(' ') + 1));
            Process p = new ProcessBuilder("java", "-cp", cp, "Player").redirectError(ProcessBuilder.Redirect.DISCARD).start();
            BufferedWriter w = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            long maxMs = 0; int turns = 0;
            while (!g.over && turns < 500) {
                w.write(input(g)); w.flush();
                long t0 = System.nanoTime();
                String out = r.readLine();
                long ms = (System.nanoTime() - t0) / 1_000_000;
                if (turns > 0) maxMs = Math.max(maxMs, ms);
                String[] parts = out.trim().split(" ");
                g.step(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                turns++;
            }
            p.destroy();
            System.out.printf("T%-2d score=%-8d humans=%d turns=%d max_ms=%d%n", t, g.score, g.humans, turns, maxMs);
            total += g.score;
        }
        System.out.println("TOTAL " + total);
    }
}
