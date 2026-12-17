package dev.danielstephenson.arbor.heraldry;

/** Scales an image to fit 128 x 128, keeping its proportions, centred and padded with transparent pixels. Pure code. */
final class Fit {
    static final int SIDE = 128;

    private Fit() {}

    /** Area averaging (alpha weighted) when shrinking, nearest pixel when enlarging. {@code src} is row by row ARGB. */
    static int[] toMap(int[] src, int w, int h) {
        if (w < 1 || h < 1 || src.length != w * h) {
            throw new IllegalArgumentException("bad image size " + w + " x " + h);
        }
        double scale = Math.min((double) SIDE / w, (double) SIDE / h);
        int tw = Math.max(1, (int) Math.round(w * scale));
        int th = Math.max(1, (int) Math.round(h * scale));
        int ox = (SIDE - tw) / 2;
        int oy = (SIDE - th) / 2;
        int[] out = new int[SIDE * SIDE];
        for (int ty = 0; ty < th; ty++) {
            for (int tx = 0; tx < tw; tx++) {
                int x0 = (int) Math.floor((double) tx * w / tw);
                int x1 = Math.max(x0 + 1, (int) Math.ceil((double) (tx + 1) * w / tw));
                int y0 = (int) Math.floor((double) ty * h / th);
                int y1 = Math.max(y0 + 1, (int) Math.ceil((double) (ty + 1) * h / th));
                x1 = Math.min(x1, w);
                y1 = Math.min(y1, h);
                long a = 0;
                long r = 0;
                long g = 0;
                long b = 0;
                int n = 0;
                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        int p = src[y * w + x];
                        int pa = p >>> 24;
                        a += pa;
                        r += (long) pa * ((p >> 16) & 0xFF);
                        g += (long) pa * ((p >> 8) & 0xFF);
                        b += (long) pa * (p & 0xFF);
                        n++;
                    }
                }
                if (a == 0) {
                    continue;
                }
                int oa = (int) (a / n);
                out[(oy + ty) * SIDE + ox + tx] = (oa << 24) | ((int) (r / a) << 16) | ((int) (g / a) << 8) | (int) (b / a);
            }
        }
        return out;
    }
}
