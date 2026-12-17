package dev.danielstephenson.arbor.heraldry;

import dev.danielstephenson.arbor.api.DataStore;
import dev.danielstephenson.arbor.api.MapImage;
import dev.danielstephenson.arbor.api.MapImages;
import dev.danielstephenson.arbor.api.Player;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/** The rules of the mod without commands: store arms, keep each player's one map in step, hand it out. */
final class ArmsService {
    /** An outcome with a message for the player. */
    record Result(boolean ok, String message) {
        static Result ok(String m) { return new Result(true, m); }
        static Result no(String m) { return new Result(false, m); }
    }

    static final String LORE_1 = "Arms of a player";
    static final String LORE_2 = "Issued by Heraldry";

    private final Function<UUID, DataStore> data;
    private final Supplier<MapImages> maps;
    private final DataStore owners;
    /** A map made for a player whose owner entry or id could not be stored yet: a retry reuses it instead of making another. */
    private final java.util.Map<UUID, Integer> pendingMaps = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * @param owners map id to the player it was made for. The game saves its map counter only with the world, so after
     *               a crash it can hand out an id again that an older player file still names; the newest owner wins here,
     *               and the older player simply gets a new map instead of drawing on somebody else's.
     */
    ArmsService(Function<UUID, DataStore> data, DataStore owners, Supplier<MapImages> maps) {
        this.data = data;
        this.owners = owners;
        this.maps = maps;
    }

    /** The player's issued map, when the world still has it and it is still theirs. */
    private Optional<MapImage> mapOf(UUID who, ArmsStore s) {
        return s.mapId().filter(id -> owners.get(Integer.toString(id)).filter(who.toString()::equals).isPresent())
                .flatMap(id -> maps.get().get(id));
    }

    private Optional<MapImage> pending(UUID who) {
        Integer id = pendingMaps.get(who);
        return id == null ? Optional.empty() : maps.get().get(id);
    }

    ArmsStore store(UUID who) {
        return new ArmsStore(data.apply(who));
    }

    /** Sets simple arms. */
    Result setSimple(UUID who, Arms arms) {
        return set(who, arms.encode(), Painter.paint(arms));
    }

    /** Sets arms from an imported 128 x 128 image. */
    Result setImage(UUID who, int[] pixels) {
        return set(who, "image:" + Images.encode(pixels), pixels);
    }

    private Result set(UUID who, String encoded, int[] pixels) {
        ArmsStore s = store(who);
        if (!s.write(encoded)) {
            return Result.no("the stored arms of this player cannot be read, so they are left as they are ("
                    + s.read().unreadable() + "); see the server log");
        }
        int redrawn = redraw(who, s, pixels);
        return Result.ok(redrawn > 0 ? "Arms set; the issued map was redrawn."
                : redrawn < 0 ? "Arms set; the issued map could not be redrawn (it is redrawn the next time it is issued)." : "Arms set.");
    }

    /** Removes the arms; the issued map is drawn empty. */
    Result clear(UUID who) {
        ArmsStore s = store(who);
        if (!s.clear()) {
            return Result.no("the stored arms of this player cannot be read, so they are left as they are ("
                    + s.read().unreadable() + "); see the server log");
        }
        redraw(who, s, new int[Painter.SIDE * Painter.SIDE]);
        return Result.ok("Arms removed.");
    }

    /** Redraws the player's map if one was issued and is still ours; returns 1 if it was redrawn, 0 if there is none, -1 if the redraw failed. */
    private int redraw(UUID who, ArmsStore s, int[] pixels) {
        Optional<MapImage> image = mapOf(who, s);
        if (image.isEmpty()) {
            return 0;   // the world no longer has it; the next issue makes a new one
        }
        try {
            image.get().setPixels(pixels);
        } catch (RuntimeException e) {
            return -1;   // the arms are stored; only the picture could not be redrawn
        }
        return 1;
    }

    /** Gives the target a map of their own arms (the same map id every time, so copies never diverge). */
    Result issue(Player target) {
        ArmsStore s = store(target.uuid());
        ArmsStore.State state = s.read();
        if (!state.readable()) {
            return Result.no("the stored arms cannot be read (" + state.unreadable() + "); see the server log");
        }
        if (state.none()) {
            return Result.no(target.name() + " has no arms yet");
        }
        if (s.mapDamaged()) {
            return Result.no("the stored map id of this player cannot be read, so it is left as it is; see the server log");
        }
        MapImage image = mapOf(target.uuid(), s).orElse(null);
        try {
            if (image == null) {
                image = pending(target.uuid()).orElseGet(() -> maps.get().create(state.pixels()));
                pendingMaps.put(target.uuid(), image.id());   // kept until the owner entry and map id are stored: a retry reuses this map
                owners.set(Integer.toString(image.id()), target.uuid().toString());
                if (!s.setMapId(image.id())) {
                    return Result.no("the stored map id of this player cannot be read, so it is left as it is; see the server log");
                }
                pendingMaps.remove(target.uuid());
            }
            image.setPixels(state.pixels());
        } catch (RuntimeException e) {
            return Result.no("the map could not be made or drawn (" + e.getMessage() + "); see the server log");
        }
        String name = "Arms of " + Text.clean(target.name(), 16);
        return image.give(target, name, List.of(LORE_1, LORE_2))
                ? Result.ok("A map of the arms of " + target.name() + " was given.")
                : Result.no("the game refused the map; see the server log");
    }
}
