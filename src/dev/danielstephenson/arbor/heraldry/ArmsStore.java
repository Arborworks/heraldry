package dev.danielstephenson.arbor.heraldry;

import dev.danielstephenson.arbor.api.DataStore;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * One player's arms in the player's own data: {@code v} (format version, 1), {@code arms} ({@code simple:...} or
 * {@code image:<Base64 PNG, 128 x 128>}) and {@code map} (the map id issued for them). A value that cannot be read
 * (a newer version, damaged text) is kept as it is and reported; nothing is written over it.
 */
final class ArmsStore {
    static final String VERSION = "1";
    private final DataStore data;

    ArmsStore(DataStore data) {
        this.data = data;
    }

    /** State of the stored arms. */
    record State(int[] pixels, String stored, String unreadable) {
        boolean none() { return pixels == null && unreadable == null; }
        boolean readable() { return unreadable == null; }
    }

    State read() {
        Optional<String> arms = data.get("arms");
        if (arms.isEmpty()) {
            return new State(null, null, null);
        }
        String v = data.get("v", "");
        if (!VERSION.equals(v)) {
            return new State(null, arms.get(), "stored by a different version (v=" + v + ")");
        }
        String value = arms.get();
        if (value.startsWith(Arms.PREFIX)) {
            Optional<Arms> a = Arms.decode(value);
            return a.isPresent() ? new State(Painter.paint(a.get()), value, null) : new State(null, value, "damaged simple arms");
        }
        if (value.startsWith("image:")) {
            Images.Loaded l = Images.decodeStored(value.substring(6));
            return l.error() == null ? new State(l.pixels(), value, null) : new State(null, value, l.error());
        }
        return new State(null, value, "unknown kind");
    }

    /** Whether any arms are stored, readable or not. */
    boolean hasArms() {
        return data.get("arms").isPresent();
    }

    /** Stores arms (and keeps the issued map id). Refuses (returns false) when the current value is unreadable. */
    boolean write(String encoded) {
        if (!read().readable()) {
            return false;
        }
        Map<String, String> all = new HashMap<>();
        all.put("v", VERSION);
        all.put("arms", encoded);
        data.setAll(all);
        return true;
    }

    /** Removes the arms (the issued map id stays, so the same map is used again). False when unreadable. */
    boolean clear() {
        if (!read().readable()) {
            return false;
        }
        data.remove("arms");
        return true;
    }

    /** The map id issued for this player, if one was stored. */
    Optional<Integer> mapId() {
        return data.get("map").flatMap(s -> {
            try {
                return Optional.of(Integer.parseInt(s));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        });
    }

    /** Whether a {@code map} value is stored that is not a whole number (damaged): it is kept as it is, never overwritten. */
    boolean mapDamaged() {
        return data.get("map").isPresent() && mapId().isEmpty();
    }

    /** Stores the issued map id. False (nothing written) when the stored value is damaged. */
    boolean setMapId(int id) {
        if (mapDamaged()) {
            return false;
        }
        data.set("map", Integer.toString(id));
        return true;
    }
}
