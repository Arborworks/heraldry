package dev.danielstephenson.arbor.heraldry;

import java.util.Optional;

/** A simple coat of arms: a divided field and one charge. Stored as {@code simple:division:tincture1:tincture2:charge:chargeTincture}. */
record Arms(Division division, Tincture first, Tincture second, Charge charge, Tincture chargeTincture) {
    static final String PREFIX = "simple:";

    String encode() {
        return PREFIX + division.word() + ":" + first.word() + ":" + second.word() + ":" + charge.word() + ":" + chargeTincture.word();
    }

    /** The arms of an encoded value, or empty when it is not exactly that form. */
    static Optional<Arms> decode(String value) {
        if (value == null || !value.startsWith(PREFIX)) {
            return Optional.empty();
        }
        String[] p = value.substring(PREFIX.length()).split(":", -1);
        if (p.length != 5) {
            return Optional.empty();
        }
        return build(p[0], p[1], p[2], p[3], p[4]);
    }

    /** From five words (as typed in a command or chosen in the form). */
    static Optional<Arms> build(String division, String first, String second, String charge, String chargeTincture) {
        Optional<Division> d = Division.parse(division);
        Optional<Tincture> a = Tincture.parse(first);
        Optional<Tincture> b = Tincture.parse(second);
        Optional<Charge> c = Charge.parse(charge);
        Optional<Tincture> t = Tincture.parse(chargeTincture);
        if (d.isEmpty() || a.isEmpty() || b.isEmpty() || c.isEmpty() || t.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Arms(d.get(), a.get(), b.get(), c.get(), t.get()));
    }
}
