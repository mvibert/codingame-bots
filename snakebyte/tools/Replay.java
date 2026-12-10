import java.nio.file.*;
import java.util.*;

/** Replays a test-game log (with DEBUG input lines) through Player.State and reports engine mismatches. */
public class Replay {
    static Player.State parseTurn(String[] t, Set<Integer> mine) {
        int p = 1;
        Player.State s = new Player.State();
        s.apple = new boolean[Player.W * Player.H];
        int pc = Integer.parseInt(t[p++]);
        for (int i = 0; i < pc; i++) { int x = Integer.parseInt(t[p++]), y = Integer.parseInt(t[p++]); s.apple[y * Player.W + x] = true; }
        s.apples = pc;
        int sc = Integer.parseInt(t[p++]);
        s.n = sc; s.id = new int[sc]; s.owner = new int[sc]; s.alive = new boolean[sc]; s.body = new int[sc][]; s.len = new int[sc];
        for (int i = 0; i < sc; i++) {
            s.id[i] = Integer.parseInt(t[p++]);
            String[] parts = t[p++].split(":");
            s.owner[i] = mine.contains(s.id[i]) ? 0 : 1; s.alive[i] = true; s.len[i] = parts.length;
            s.body[i] = new int[parts.length + 8];
            for (int j = 0; j < parts.length; j++) {
                String[] xy = parts[j].split(",");
                s.body[i][j] = Player.key(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
            }
        }
        return s;
    }

    static String describe(Player.State s) {
        TreeMap<Integer, String> m = new TreeMap<>();
        for (int i = 0; i < s.n; i++) if (s.alive[i]) {
            StringBuilder b = new StringBuilder();
            for (int j = 0; j < s.len[i]; j++) { if (j > 0) b.append(':'); b.append(Player.kx(s.body[i][j])).append(',').append(Player.ky(s.body[i][j])); }
            m.put(s.id[i], b.toString());
        }
        int a = 0; for (boolean x : s.apple) if (x) a++;
        return m + " apples=" + a;
    }

    public static void main(String[] args) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(args[0]));
        String init = null; List<String> turns = new ArrayList<>();
        List<String> mineOut = new ArrayList<>(), oppOut = new ArrayList<>();
        String curAgent = null;
        for (String l : lines) {
            String t = l.trim();
            if (t.startsWith("frame ")) { curAgent = t.contains("agent 0") ? "0" : t.contains("agent 1") ? "1" : null; continue; }
            if (t.startsWith("stderr: INIT")) init = t.substring(8);
            else if (t.startsWith("stderr: T ")) turns.add(t.substring(8));
            else if (t.startsWith("stdout: ")) { if ("0".equals(curAgent)) mineOut.add(t.substring(8)); else if ("1".equals(curAgent)) oppOut.add(t.substring(8)); }
        }
        String[] it = init.split(" ");
        Player.myId = Integer.parseInt(it[1]); Player.W = Integer.parseInt(it[2]); Player.H = Integer.parseInt(it[3]);
        Player.wall = new boolean[Player.W * Player.H];
        for (int y = 0; y < Player.H; y++) for (int x = 0; x < Player.W; x++) Player.wall[y * Player.W + x] = it[4 + y].charAt(x) == '#';
        int per = Integer.parseInt(it[4 + Player.H]);
        Set<Integer> mine = new HashSet<>();
        for (int i = 0; i < per; i++) mine.add(Integer.parseInt(it[5 + Player.H + i]));
        int bad = 0;
        for (int k = 0; k + 1 < turns.size() && k < oppOut.size(); k++) {
            Player.State s = parseTurn(turns.get(k).split(" "), mine);
            int[] dirs = new int[s.n]; Arrays.fill(dirs, -1);
            int ok = k + Integer.parseInt(System.getProperty("off", "0")); int mk = k + Integer.parseInt(System.getProperty("moff", "0")); if (ok < 0 || ok >= oppOut.size() || mk < 0 || mk >= mineOut.size()) continue;
            for (String out : new String[]{mineOut.get(mk), oppOut.get(ok)}) for (String cmd : out.split(";")) {
                String[] c = cmd.trim().split(" ");
                if (c.length < 2) continue;
                int id; try { id = Integer.parseInt(c[0]); } catch (Exception e) { continue; }
                int d = Arrays.asList(Player.DN).indexOf(c[1]);
                for (int i = 0; i < s.n; i++) if (s.id[i] == id) dirs[i] = d;
            }
            s.step(dirs);
            String got = describe(s), exp = describe(parseTurn(turns.get(k + 1).split(" "), mine));
            if (!got.equals(exp)) { bad++; if (bad <= 3) System.out.println("turn " + k + "\n got " + got + "\n exp " + exp); }
        }
        System.out.println("turns checked: " + Math.min(turns.size() - 1, oppOut.size()) + ", mismatches: " + bad);
        // deaths of my snakes
        Set<Integer> prev = null;
        for (int k = 0; k < turns.size(); k++) {
            Player.State s = parseTurn(turns.get(k).split(" "), mine);
            Set<Integer> ids = new TreeSet<>(); for (int i = 0; i < s.n; i++) ids.add(s.id[i]);
            if (prev != null) for (int id : prev) if (!ids.contains(id)) System.out.println("turn " + k + ": snake " + id + (mine.contains(id) ? " (mine)" : " (opp)") + " died");
            prev = ids;
        }
    }
}
