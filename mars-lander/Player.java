import java.util.*;

/**
 * Mars Lander (optimization) - rolling-horizon genetic algorithm.
 * Each turn: evolve plans (sequence of target angle/power) simulated with the exact
 * game physics, then play the first command of the best plan.
 * Fitness: landed -> big bonus + remaining fuel; crashed -> distance along the surface
 * to the landing zone and speed/angle excess.
 */
class Player {
    static final double G = 3.711;
    static final int L = 220;          // genes per plan (one per turn)
    static final int POP = 80;
    static final int ELITE = 6;
    static final long BUDGET_NS = 85_000_000L;
    static final double MAX_VX = 19.7, MAX_VY = 39.7; // safety margins under 20 / 40

    static int n;
    static int[] sx, sy;
    static int flatL, flatR, flatY;
    static double[] cum;               // cumulative surface length at each point
    static int[] segAt = new int[7001]; // index of the surface segment containing x
    static final double[] SIN = new double[181], COS = new double[181];

    static int[][] pa = new int[POP][L], pp = new int[POP][L];
    static int[][] na = new int[POP][L], np = new int[POP][L];
    static double[] fit = new double[POP];
    static final Random rnd = new Random(42);

    // current (exact) state
    static double X, Y, VX, VY;
    static int F, R, P;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        n = in.nextInt();
        sx = new int[n]; sy = new int[n];
        for (int i = 0; i < n; i++) { sx[i] = in.nextInt(); sy[i] = in.nextInt(); }
        for (int i = 0; i + 1 < n; i++)
            if (sy[i] == sy[i + 1] && sx[i + 1] - sx[i] >= 1000) { flatL = sx[i]; flatR = sx[i + 1]; flatY = sy[i]; }
        cum = new double[n];
        for (int i = 1; i < n; i++) cum[i] = cum[i - 1] + Math.hypot(sx[i] - sx[i - 1], sy[i] - sy[i - 1]);
        for (int i = 0; i + 1 < n; i++) for (int xx = sx[i]; xx <= sx[i + 1] && xx <= 7000; xx++) segAt[xx] = i;
        for (int a = -90; a <= 90; a++) { double r = Math.toRadians(a); SIN[a + 90] = Math.sin(r); COS[a + 90] = Math.cos(r); }

        boolean first = true;
        while (true) {
            int x = in.nextInt(), y = in.nextInt(), hs = in.nextInt(), vs = in.nextInt(), f = in.nextInt(), r = in.nextInt(), p = in.nextInt();
            long start = System.nanoTime();
            if (first || Math.abs(X - x) > 1.5 || Math.abs(Y - y) > 1.5 || Math.abs(VX - hs) > 1.5 || Math.abs(VY - vs) > 1.5) {
                if (!first) System.err.println("resync");
                X = x; Y = y; VX = hs; VY = vs;
            }
            F = f; R = r; P = p;
            if (first) { initPop(); first = false; } else shiftPop();

            int gens = 0;
            evaluate();
            while (System.nanoTime() - start < BUDGET_NS) { evolve(); evaluate(); gens++; }

            int best = 0;
            for (int i = 1; i < POP; i++) if (fit[i] > fit[best]) best = i;
            int ta = pa[best][0], tp = pp[best][0];
            System.err.println("gens=" + gens + " fit=" + (long) fit[best]);

            // advance own exact state with the command
            int nr = R + clamp(ta - R, -15, 15);
            int npw = P + clamp(tp - P, -1, 1);
            if (npw > F) npw = F;
            double ax = -npw * SIN[nr + 90], ay = npw * COS[nr + 90] - G;
            X += VX + ax * 0.5; Y += VY + ay * 0.5; VX += ax; VY += ay;

            System.out.println(nr + " " + npw);
        }
    }

    static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }

    static void randomPlan(int[] a, int[] p, int from) {
        // piecewise-constant targets: hold a random (angle, power) for 3..30 turns
        int i = from;
        while (i < L) {
            int ca = rnd.nextInt(5) == 0 ? 0 : rnd.nextInt(181) - 90;
            int cp = rnd.nextInt(3) == 0 ? rnd.nextInt(5) : 3 + rnd.nextInt(2);
            int len = 3 + rnd.nextInt(28);
            for (int j = 0; j < len && i < L; j++, i++) { a[i] = ca; p[i] = cp; }
        }
    }

    static void initPop() {
        for (int k = 0; k < POP; k++) {
            randomPlan(pa[k], pp[k], 0);
        }
    }

    static void shiftPop() {
        for (int k = 0; k < POP; k++) {
            System.arraycopy(pa[k], 1, pa[k], 0, L - 1);
            System.arraycopy(pp[k], 1, pp[k], 0, L - 1);
            pa[k][L - 1] = pa[k][L - 2]; pp[k][L - 1] = pp[k][L - 2];
        }
    }

    static void evaluate() { for (int k = 0; k < POP; k++) fit[k] = simulate(pa[k], pp[k]); }

    static int tournament() {
        int a = rnd.nextInt(POP), b = rnd.nextInt(POP), c = rnd.nextInt(POP);
        int w = fit[a] > fit[b] ? a : b;
        return fit[c] > fit[w] ? c : w;
    }

    static void evolve() {
        Integer[] idx = new Integer[POP];
        for (int i = 0; i < POP; i++) idx[i] = i;
        Arrays.sort(idx, (i, j) -> Double.compare(fit[j], fit[i]));
        for (int e = 0; e < ELITE; e++) {
            System.arraycopy(pa[idx[e]], 0, na[e], 0, L);
            System.arraycopy(pp[idx[e]], 0, np[e], 0, L);
        }
        int exploit = ELITE + (POP - ELITE) / 3;
        for (int k = ELITE; k < exploit; k++) { // small variations around the best plan
            int b = idx[0];
            System.arraycopy(pa[b], 0, na[k], 0, L);
            System.arraycopy(pp[b], 0, np[k], 0, L);
            int i = rnd.nextInt(Math.min(L, 100)), len = 1 + rnd.nextInt(8);
            if (rnd.nextBoolean()) {
                int da = rnd.nextBoolean() ? 1 + rnd.nextInt(5) : -1 - rnd.nextInt(5);
                for (int j = i; j < Math.min(L, i + len); j++) na[k][j] = clamp(na[k][j] + da, -90, 90);
            } else {
                int dp = rnd.nextBoolean() ? 1 : -1;
                for (int j = i; j < Math.min(L, i + len); j++) np[k][j] = clamp(np[k][j] + dp, 0, 4);
            }
        }
        for (int k = exploit; k < POP; k++) {
            int m = tournament(), d = tournament();
            int type = rnd.nextInt(3);
            if (type == 0) { // arithmetic crossover
                double w = rnd.nextDouble();
                for (int i = 0; i < L; i++) {
                    na[k][i] = (int) Math.round(w * pa[m][i] + (1 - w) * pa[d][i]);
                    np[k][i] = (int) Math.round(w * pp[m][i] + (1 - w) * pp[d][i]);
                }
            } else if (type == 1) { // single-point crossover
                int cut = rnd.nextInt(L);
                for (int i = 0; i < L; i++) {
                    int s = i < cut ? m : d;
                    na[k][i] = pa[s][i]; np[k][i] = pp[s][i];
                }
            } else { // copy + local mutation
                System.arraycopy(pa[m], 0, na[k], 0, L);
                System.arraycopy(pp[m], 0, np[k], 0, L);
            }
            // mutation
            int muts = 1 + rnd.nextInt(3);
            for (int t = 0; t < muts; t++) {
                int i = rnd.nextInt(Math.min(L, 120)), len = 1 + rnd.nextInt(15);
                int da = rnd.nextInt(31) - 15, dp = rnd.nextInt(3) - 1;
                boolean ang = rnd.nextBoolean();
                for (int j = i; j < Math.min(L, i + len); j++) {
                    if (ang) na[k][j] = clamp(na[k][j] + da, -90, 90);
                    else np[k][j] = clamp(np[k][j] + dp, 0, 4);
                }
            }
            if (rnd.nextInt(20) == 0) randomPlan(na[k], np[k], rnd.nextInt(L));
        }
        int[][] t = pa; pa = na; na = t;
        t = pp; pp = np; np = t;
    }

    static double groundY(double x) {
        int i = segAt[(int) x];
        return sy[i] + (sy[i + 1] - sy[i]) * (x - sx[i]) / (double) (sx[i + 1] - sx[i]);
    }

    /** True if a surface vertex strictly between x0 and x1 lies above (or within 15 m of) the move line. */
    static boolean hitsVertex(double x0, double y0, double x1, double y1) {
        double lo = Math.min(x0, x1), hi = Math.max(x0, x1);
        for (int i = segAt[(int) lo] + 1; i + 1 < n; i++) {
            if (sx[i] <= lo) continue;
            if (sx[i] >= hi) break;
            // the corners of the flat zone border slopes: passing below them hits the slope
            boolean flatCorner = sy[i] == flatY && (sx[i] == flatL || sx[i] == flatR);
            double ly = y0 + (y1 - y0) * (sx[i] - x0) / (x1 - x0);
            if (ly <= sy[i] + (flatCorner ? 0.5 : 8)) return true;
        }
        return false;
    }

    static double pathPos(double x) {
        for (int i = 0; i + 1 < n; i++)
            if (x >= sx[i] && x <= sx[i + 1]) {
                double t = (x - sx[i]) / (double) (sx[i + 1] - sx[i]);
                return cum[i] + t * (cum[i + 1] - cum[i]);
            }
        return cum[n - 1];
    }

    static double simulate(int[] ga, int[] gp) {
        double x = X, y = Y, vx = VX, vy = VY;
        int f = F, r = R, p = P;
        for (int i = 0; i < 400; i++) {
            int g = i < L ? i : L - 1;
            r += clamp(ga[g] - r, -15, 15);
            p += clamp(gp[g] - p, -1, 1);
            if (p > f) p = f;
            f -= p;
            double ax = -p * SIN[r + 90], ay = p * COS[r + 90] - G;
            double nx = x + vx + ax * 0.5, ny = y + vy + ay * 0.5;
            vx += ax; vy += ay;
            if (nx < 0 || nx >= 7000 || ny >= 3000) {
                double c = (flatL + flatR) * 0.5;
                return -200000 - Math.abs(nx - c);
            }
            boolean overFlat = nx > flatL && nx < flatR;
            boolean clip = hitsVertex(x, y, nx, ny);
            if (clip || ny <= groundY(nx) + (overFlat ? 0 : 8) || ny < 0) {
                double exh = Math.max(0, Math.abs(vx) - MAX_VX), exv = Math.max(0, Math.abs(vy) - MAX_VY);
                boolean onFlat = !clip && ny <= flatY + 1 && nx > flatL + 12 && nx < flatR - 12;
                if (onFlat) {
                    if (r == 0 && exh == 0 && exv == 0) return 1_000_000 + f;
                    return 100_000 - 300 * (exh + exv) - 100 * Math.abs(r);
                }
                double cx = Math.max(flatL + 50, Math.min(flatR - 50, nx));
                double dist = Math.abs(pathPos(nx) - pathPos(cx));
                return 50_000 - 5 * dist - 20 * (exh + exv);
            }
            x = nx; y = ny;
        }
        return -100_000;
    }
}
