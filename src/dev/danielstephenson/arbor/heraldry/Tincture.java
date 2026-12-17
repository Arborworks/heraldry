package dev.danielstephenson.arbor.heraldry;

import java.util.Locale;
import java.util.Optional;

/** The heraldic colours and metals of the form, with the colours they are drawn in. */
enum Tincture {
    OR(true, 0xF2C230),
    ARGENT(true, 0xF5F5F5),
    GULES(false, 0xC8202A),
    AZURE(false, 0x1F4FA8),
    VERT(false, 0x1E8A3C),
    SABLE(false, 0x1A1A1A),
    PURPURE(false, 0x7A2D8C);

    final boolean metal;
    final int rgb;

    Tincture(boolean metal, int rgb) {
        this.metal = metal;
        this.rgb = rgb;
    }

    String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<Tincture> parse(String word) {
        for (Tincture t : values()) {
            if (t.word().equals(word.toLowerCase(Locale.ROOT))) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
