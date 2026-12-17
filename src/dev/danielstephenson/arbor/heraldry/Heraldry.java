package dev.danielstephenson.arbor.heraldry;

import dev.danielstephenson.arbor.api.ArborMod;
import dev.danielstephenson.arbor.api.ArgType;
import dev.danielstephenson.arbor.api.CommandSender;
import dev.danielstephenson.arbor.api.DialogSpec;
import dev.danielstephenson.arbor.api.ModConfig;
import dev.danielstephenson.arbor.api.ModContext;
import dev.danielstephenson.arbor.api.ModLogger;
import dev.danielstephenson.arbor.api.Player;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * {@code /heraldry}: coats of arms for players, shown on maps (Arbor map images) that unmodified clients see in hand and
 * in item frames. {@code view [player]}, {@code design} (a form: division, two tinctures, a charge), {@code simple <words>},
 * {@code set <file> [player]} (operators: a PNG from the import folder), {@code files}, {@code issue [player]}, {@code clear [player]}.
 * Based on the documented behaviour of the DPC plugin Heraldry (no code of it is used); faction arms are left out.
 */
public final class Heraldry implements ArborMod {
    private ModContext ctx;
    private ModLogger log;
    private ArmsService service;
    private IssueLimiter limiter;
    private Path importFolder;
    private long maxBytes;
    private int maxSide;
    private long maxPixels;
    private boolean enforceTincture;

    @Override
    public String id() {
        return "heraldry";
    }

    @Override
    public void onLoad(ModContext context) {
        ctx = context;
        log = context.logger();
        ModConfig cfg = context.config();
        importFolder = Path.of(cfg.get("import-folder", "arbor-data/heraldry/import"));
        maxBytes = Math.max(1024, cfg.getInt("max-file-bytes", 1_048_576));
        maxSide = Math.max(16, Math.min(8192, cfg.getInt("max-image-side", 2048)));
        maxPixels = Math.max(256, Math.min(16_777_216, cfg.getInt("max-image-pixels", 4_194_304)));
        enforceTincture = cfg.getBoolean("enforce-rule-of-tincture", false);
        limiter = new IssueLimiter(cfg.getInt("issue-max", 3), Math.max(1, cfg.getInt("issue-window-seconds", 600)) * 1000L);
        service = new ArmsService(ctx::playerData, ctx.data("maps"), () -> ctx.server().mapImages());
        try {
            Files.createDirectories(importFolder);
        } catch (IOException e) {
            log.warn("could not create the import folder " + importFolder + ": " + e.getMessage() + " (/heraldry set will not work)");
        }
        ctx.commands().command("heraldry")
                .literal("view", c -> c.permission("heraldry.view", 0).optionalArgument("player", ArgType.PLAYER)
                        .executes(s -> view(s)))
                .literal("design", c -> c.permission("heraldry.design", 0).executes(s -> onlyPlayers(s, this::designForm)))
                .literal("simple", c -> c.permission("heraldry.design", 0).argument("words", ArgType.TEXT)
                        .executes(s -> onlyPlayers(s, me -> simple(me, s.args().string("words")))))
                .literal("set", c -> c.permission("heraldry.set", 2).argument("file", ArgType.WORD).suggests(this::fileNames)
                        .optionalArgument("player", ArgType.PLAYER).executes(this::set))
                .literal("files", c -> c.permission("heraldry.set", 2).executes(this::files))
                .literal("issue", c -> c.permission("heraldry.issue", 0).optionalArgument("player", ArgType.PLAYER).executes(this::issue))
                .literal("clear", c -> c.permission("heraldry.design", 0).optionalArgument("player", ArgType.PLAYER).executes(this::clear))
                .executes(s -> onlyPlayers(s, this::help));
        log.info("loaded: /heraldry (game " + ctx.gameVersion() + "), import folder " + importFolder);
    }

    private void onlyPlayers(CommandSender s, Consumer<Player> then) {
        Optional<Player> p = s.player();
        if (p.isEmpty()) {
            s.reply("Only players have arms of their own; name a player.");
            return;
        }
        then.accept(p.get());
    }

    private void help(Player me) {
        me.sendMessage("Heraldry: /heraldry view, design (a form), simple <division> <tincture> <tincture> <charge> <tincture>, issue, clear.");
        me.sendMessage("Operators: /heraldry set <file> [player], files. Divisions: " + words(Division.values())
                + ". Tinctures: " + words(Tincture.values()) + ". Charges: " + words(Charge.values()) + ".");
    }

    private static String words(Enum<?>[] values) {
        List<String> out = new ArrayList<>();
        for (Enum<?> v : values) {
            out.add(v.name().toLowerCase(java.util.Locale.ROOT));
        }
        return String.join(", ", out);
    }

    /** The target of a command: the named online player, else the sender. Null (and a message) when there is none. */
    private Player target(CommandSender s, String node) {
        if (s.args().has("player")) {
            Player p = s.args().player("player");
            if (s.player().map(me -> !me.uuid().equals(p.uuid())).orElse(true) && !s.hasPermission(node, 2)) {
                s.reply("You may only do that for yourself.");
                return null;
            }
            return p;
        }
        Optional<Player> me = s.player();
        if (me.isEmpty()) {
            s.reply("The console must name a player.");
            return null;
        }
        return me.get();
    }

    private void view(CommandSender s) {
        Player p = target(s, "heraldry.view.other");
        if (p == null) {
            return;
        }
        ArmsStore.State st = service.store(p.uuid()).read();
        if (!st.readable()) {
            s.reply(p.name() + "'s stored arms cannot be read (" + st.unreadable() + ").");
        } else if (st.none()) {
            s.reply(p.name() + " has no arms. /heraldry design makes some.");
        } else {
            Optional<Arms> a = Arms.decode(st.stored());
            s.reply(p.name() + " has arms: " + (a.isPresent() ? a.get().division().word() + " " + a.get().first().word() + " and "
                    + a.get().second().word() + ", " + a.get().charge().word() + " " + a.get().chargeTincture().word() : "an imported image") + ".");
        }
    }

    // ---- simple arms: a form and a command

    private void designForm(Player me) {
        DialogSpec.Builder b = DialogSpec.builder("Design your arms")
                .body("Pick a division, two tinctures and a charge. Colour is not set on colour, nor metal on metal.");
        b.options("division", "Field division", "plain", options(Division.values()));
        b.options("first", "First tincture", "azure", options(Tincture.values()));
        b.options("second", "Second tincture", "argent", options(Tincture.values()));
        b.options("charge", "Charge", "cross", options(Charge.values()));
        b.options("ctinct", "Charge tincture", "or", options(Tincture.values()));
        b.button("save", "Save").button("cancel", "Cancel");
        me.showDialog(b.build(), a -> {
            if (!a.button().equals("save")) {
                return;
            }
            Optional<Arms> arms = Arms.build(a.text("division"), a.text("first"), a.text("second"), a.text("charge"), a.text("ctinct"));
            if (arms.isEmpty()) {
                me.sendMessage("Those choices were not understood.");
                return;
            }
            apply(me, arms.get());
        });
    }

    private static DialogSpec.Option[] options(Enum<?>[] values) {
        DialogSpec.Option[] out = new DialogSpec.Option[values.length];
        for (int i = 0; i < values.length; i++) {
            String w = values[i].name().toLowerCase(java.util.Locale.ROOT);
            out[i] = new DialogSpec.Option(w, w);
        }
        return out;
    }

    private void simple(Player me, String text) {
        String[] w = Text.clean(text, 100).split("\\s+");
        Optional<Arms> arms = w.length == 5 ? Arms.build(w[0], w[1], w[2], w[3], w[4]) : Optional.empty();
        if (arms.isEmpty()) {
            me.sendMessage("Say: /heraldry simple <division> <tincture> <tincture> <charge> <charge tincture>. /heraldry shows the words.");
            return;
        }
        apply(me, arms.get());
    }

    private void apply(Player me, Arms arms) {
        List<String> problems = Tinctures.problems(arms);
        if (!problems.isEmpty() && enforceTincture) {
            me.sendMessage("Not set, by the rule of tincture: " + String.join("; ", problems) + ".");
            return;
        }
        ArmsService.Result r = service.setSimple(me.uuid(), arms);
        me.sendMessage(r.message());
        if (r.ok()) {
            log.info(me.name() + " set simple arms " + arms.encode());
            for (String p : problems) {
                me.sendMessage("Note (rule of tincture): " + p + ".");
            }
        }
    }

    // ---- images (operators)

    private List<String> fileNames(CommandSender s, String partial) {
        List<String> out = new ArrayList<>();
        try (Stream<Path> list = Files.list(importFolder)) {
            list.map(p -> p.getFileName().toString()).filter(PngGuard::validName).sorted().limit(100).forEach(out::add);
        } catch (IOException e) {
            return List.of();
        }
        return out;
    }

    private void files(CommandSender s) {
        List<String> names = fileNames(s, "");
        s.reply(names.isEmpty() ? "No PNG files in " + importFolder + "." : "PNG files in " + importFolder + ": " + String.join(", ", names));
    }

    private void set(CommandSender s) {
        Player p = target(s, "heraldry.set");
        if (p == null) {
            return;
        }
        String file = s.args().string("file");
        Images.Loaded l = Images.importFile(importFolder, file, maxBytes, maxSide, maxPixels);
        if (l.error() != null) {
            s.reply("Refused: " + l.error() + ".");
            log.info("import of '" + Text.clean(file, 80) + "' refused: " + l.error());
            return;
        }
        ArmsService.Result r = service.setImage(p.uuid(), l.pixels());
        s.reply(r.message());
        if (r.ok()) {
            log.info("arms of " + p.name() + " set from " + file);
        }
    }

    private void clear(CommandSender s) {
        Player p = target(s, "heraldry.set");
        if (p != null) {
            s.reply(service.clear(p.uuid()).message());
        }
    }

    private void issue(CommandSender s) {
        Player p = target(s, "heraldry.set");
        if (p == null) {
            return;
        }
        // limited per issuing player; the console is not limited
        Optional<Player> issuer = s.player();
        if (issuer.isPresent() && service.store(p.uuid()).hasArms()) { // a refused issue does not use up a turn
            long wait = limiter.tryIssue(issuer.get().uuid(), System.currentTimeMillis());
            if (wait > 0) {
                s.reply("Maps can only be issued so often; try again in " + (wait / 1000 + 1) + " seconds.");
                return;
            }
        }
        try {
            ArmsService.Result r = service.issue(p);
            s.reply(r.message());
            if (r.ok()) {
                log.info("map of the arms of " + p.name() + " issued");
            }
        } catch (IllegalStateException | IllegalArgumentException | UnsupportedOperationException e) {
            s.reply("The map could not be made: " + e.getMessage());
            log.warn("issue failed: " + e.getMessage());
        }
    }
}
