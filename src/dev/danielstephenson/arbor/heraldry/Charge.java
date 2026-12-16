package dev.danielstephenson.arbor.heraldry;

import java.util.Locale;
import java.util.Optional;

/** The simple, original charges: plain shapes computed from a few lines, no art is bundled. */
enum Charge {
    NONE, CROSS, SALTIRE, CHEVRON, ROUNDEL, LOZENGE, STAR, CRESCENT, BORDURE;

    private static final double[] STAR_X = new double[10];
    private static final double[] STAR_Y = new double[10];

    static {
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? 0.48 : 0.2;
            double a = Math.toRadians(-90 + 36 * i);
            STAR_X[i] = r * Math.cos(a);
            STAR_Y[i] = r * Math.sin(a);
        }
    }

    String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<Charge> parse(String word) {
        for (Charge c : values()) {
            if (c.word().equals(word.toLowerCase(Locale.ROOT))) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    /** Whether the point (u, v in -1..1, v down) is inside the charge. {@code edge} is how far from the shield edge the point is (0..1, 1 = centre). */
    boolean covers(double u, double v, double edge) {
        double cv = v + 0.05;
        return switch (this) {
            case NONE -> false;
            case CROSS -> Math.abs(u) < 0.14 || Math.abs(cv) < 0.14;
            case SALTIRE -> Math.abs(Math.abs(u) - Math.abs(cv)) < 0.15;
            case CHEVRON -> Math.abs(cv + 0.8 * Math.abs(u) - 0.15) < 0.15;
            case ROUNDEL -> u * u + cv * cv < 0.4 * 0.4;
            case LOZENGE -> Math.abs(u) + Math.abs(cv) < 0.55;
            case STAR -> inStar(u, cv);
            case CRESCENT -> u * u + cv * cv < 0.45 * 0.45 && (u - 0.2) * (u - 0.2) + cv * cv >= 0.38 * 0.38;
            case BORDURE -> edge < 0.16;
        };
    }

    private static boolean inStar(double x, double y) {
        boolean in = false;
        for (int i = 0, j = 9; i < 10; j = i++) {
            if ((STAR_Y[i] > y) != (STAR_Y[j] > y)
                    && x < (STAR_X[j] - STAR_X[i]) * (y - STAR_Y[i]) / (STAR_Y[j] - STAR_Y[i]) + STAR_X[i]) {
                in = !in;
            }
        }
        return in;
    }
}
