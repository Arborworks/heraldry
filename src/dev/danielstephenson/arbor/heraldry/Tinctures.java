package dev.danielstephenson.arbor.heraldry;

import java.util.ArrayList;
import java.util.List;

/** The rule of tincture: colour is not set on colour, nor metal on metal. A pure check, shown as advice. */
final class Tinctures {
    private Tinctures() {}

    /** What is wrong with the arms by the rule of tincture; empty when nothing is. */
    static List<String> problems(Arms a) {
        List<String> out = new ArrayList<>();
        boolean divided = a.division() != Division.PLAIN;
        if (divided && a.first() == a.second()) {
            out.add("both halves of the field are " + a.first().word() + ", so the division cannot be seen");
        }
        if (a.charge() == Charge.NONE) {
            return out;
        }
        if (a.chargeTincture() == a.first() || (divided && a.chargeTincture() == a.second())) {
            out.add("the " + a.charge().word() + " is " + a.chargeTincture().word() + " on a field that is also "
                    + a.chargeTincture().word() + ", so it would be lost");
        }
        // A charge over two different classes (a metal half and a colour half) is the usual exception.
        boolean crossesClasses = divided && a.first().metal != a.second().metal;
        if (!crossesClasses) {
            boolean fieldMetal = a.first().metal;
            if (a.chargeTincture().metal == fieldMetal) {
                out.add((fieldMetal ? "metal on metal" : "colour on colour") + ": the " + a.charge().word() + " ("
                        + a.chargeTincture().word() + ") on " + a.first().word()
                        + (divided ? " and " + a.second().word() : ""));
            }
        }
        return out;
    }
}
