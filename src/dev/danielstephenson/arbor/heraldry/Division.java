package dev.danielstephenson.arbor.heraldry;

import java.util.Locale;
import java.util.Optional;

/** How the field is divided between its two tinctures. */
enum Division {
    PLAIN, PALE, FESS, BEND, SALTIRE, CHEVRON, QUARTERLY;

    String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<Division> parse(String word) {
        for (Division d : values()) {
            if (d.word().equals(word.toLowerCase(Locale.ROOT))) {
                return Optional.of(d);
            }
        }
        return Optional.empty();
    }

    /** True when the first tincture covers the point (u, v in -1..1, v down). */
    boolean first(double u, double v) {
        return switch (this) {
            case PLAIN -> true;
            case PALE -> u < 0;
            case FESS -> v < 0;
            case BEND -> v < u;
            case SALTIRE -> Math.abs(v) > Math.abs(u);
            case CHEVRON -> v <= 0.35 - 0.9 * Math.abs(u);
            case QUARTERLY -> (u < 0) == (v < 0);
        };
    }
}
