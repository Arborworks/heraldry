package dev.danielstephenson.arbor.heraldry;

/** Draws simple arms on a heater-shaped shield, 128 x 128 ARGB, pure code. Outside the shield stays transparent. */
final class Painter {
    static final int SIDE = 128;
    private static final int INK = 0xFF1A1A1A;
    private static final int OUTLINE = 3;

    private Painter() {}

    /** Whether a pixel is on the shield. */
    static boolean inside(int x, int y) {
        if (y < 2 || y > 125) {
            return false;
        }
        double half = y < 62 ? 58 : 58 * Math.sqrt(Math.max(0, 1 - Math.pow((y - 62) / 64.0, 2)));
        return Math.abs(x - 63.5) <= half;
    }

    static int[] paint(Arms arms) {
        int[] out = new int[SIDE * SIDE];
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                if (!inside(x, y)) {
                    continue;
                }
                int d = depth(x, y);
                if (d < OUTLINE) {
                    out[y * SIDE + x] = INK;
                    continue;
                }
                double u = (x - 63.5) / 64.0;
                double v = (y - 63.5) / 64.0;
                double edge = Math.min(1.0, d / 64.0);
                Tincture t = arms.charge().covers(u, v, edge) ? arms.chargeTincture()
                        : arms.division().first(u, v) ? arms.first() : arms.second();
                out[y * SIDE + x] = 0xFF000000 | t.rgb;
            }
        }
        return out;
    }

    /** Distance in pixels (capped at 64) to the nearest pixel outside the shield, measured along 8 directions. */
    private static int depth(int x, int y) {
        int best = 64;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        for (int[] d : dirs) {
            for (int s = 1; s < best; s++) {
                if (!inside(x + d[0] * s, y + d[1] * s)) {
                    best = s;
                    break;
                }
            }
        }
        return best;
    }
}
