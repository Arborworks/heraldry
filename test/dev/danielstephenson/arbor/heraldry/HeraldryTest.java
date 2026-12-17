package dev.danielstephenson.arbor.heraldry;

import dev.danielstephenson.arbor.api.DataStore;
import dev.danielstephenson.arbor.api.MapImage;
import dev.danielstephenson.arbor.api.MapImages;
import dev.danielstephenson.arbor.api.Player;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import javax.imageio.ImageIO;

/** Plain-main checks of the pure code, the image import and the service (no game). */
public final class HeraldryTest {
    private static int checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            throw new AssertionError("FAIL: " + what);
        }
    }

    static class Mem implements DataStore {
        final Map<String, String> m = new HashMap<>();
        @Override public Optional<String> get(String key) { return Optional.ofNullable(m.get(key)); }
        @Override public void set(String key, String value) { m.put(key, value); }
        @Override public void remove(String key) { m.remove(key); }
        @Override public Set<String> keys() { return new TreeSet<>(m.keySet()); }
    }

    static final class FakeMaps implements MapImages {
        final Map<Integer, int[]> pictures = new HashMap<>();
        final Set<Integer> foreign = new TreeSet<>();
        int next = 100;
        int redraws;
        boolean failDraw;
        @Override public MapImage create(int[] argb) {
            int id = next++;
            pictures.put(id, argb.clone());
            return image(id);
        }
        @Override public Optional<MapImage> get(int mapId) {
            return pictures.containsKey(mapId) ? Optional.of(image(mapId)) : Optional.empty();
        }
        MapImage image(int id) {
            return new MapImage() {
                @Override public int id() { return id; }
                @Override public void setPixels(int[] argb) { if (failDraw) throw new IllegalStateException("draw failed"); pictures.put(id, argb.clone()); redraws++; }
                @Override public boolean give(Player player, String name, List<String> lore) {
                    given.add(id + "|" + name + "|" + String.join("/", lore));
                    return true;
                }
            };
        }
        final List<String> given = new ArrayList<>();
    }

    static Player player(UUID id, String name) {
        return (Player) Proxy.newProxyInstance(HeraldryTest.class.getClassLoader(), new Class<?>[] {Player.class}, (p, m, a) ->
                switch (m.getName()) {
                    case "uuid" -> id;
                    case "name" -> name;
                    case "hashCode" -> id.hashCode();
                    case "equals" -> p == a[0];
                    case "toString" -> name;
                    default -> null;
                });
    }

    static void png(Path file, int w, int h, int argb) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setRGB(x, y, argb);
            }
        }
        ImageIO.write(img, "png", file.toFile());
    }

    public static void main(String[] args) throws Exception {
        arms();
        tincture();
        fit();
        guard();
        limiter();
        importing();
        service();
        System.out.println("HeraldryTest: PASS (" + checks + " checks)");
    }

    static void arms() {
        Arms a = new Arms(Division.PALE, Tincture.AZURE, Tincture.ARGENT, Charge.STAR, Tincture.OR);
        check(Arms.decode(a.encode()).equals(Optional.of(a)), "arms survive encode and decode");
        for (String bad : new String[] {null, "", "simple:", "simple:pale:azure", "simple:pale:blue:argent:star:or", "simple:pale:azure:argent:star:or:x", "image:abc"}) {
            check(Arms.decode(bad).isEmpty(), "bad arms refused: " + bad);
        }
        int[] px = Painter.paint(a);
        check(px.length == 16384, "a painting has 16384 pixels");
        check(px[0] == 0, "the corner outside the shield is transparent");
        check(px[40 * 128 + 20] == (0xFF000000 | Tincture.AZURE.rgb), "left of the pale line is the first tincture");
        check(px[40 * 128 + 110] == (0xFF000000 | Tincture.ARGENT.rgb), "right of the pale line is the second tincture");
        check(px[2 * 128 + 64] == 0xFF1A1A1A, "the shield has an outline");
        int opaque = 0;
        for (int p : px) {
            opaque += (p >>> 24) == 255 ? 1 : 0;
        }
        check(opaque > 8000 && opaque < 14000, "the shield covers a sensible part of the map: " + opaque);
        for (Division d : Division.values()) {
            for (Charge c : Charge.values()) {
                int[] p = Painter.paint(new Arms(d, Tincture.GULES, Tincture.ARGENT, c, Tincture.SABLE));
                check(p[64 * 128 + 64] != 0, "the centre is painted: " + d + " " + c);
            }
        }
        int sable = 0;
        for (int p : Painter.paint(new Arms(Division.PLAIN, Tincture.OR, Tincture.OR, Charge.ROUNDEL, Tincture.GULES))) {
            sable += p == (0xFF000000 | Tincture.GULES.rgb) ? 1 : 0;
        }
        check(sable > 1900 && sable < 2250, "a roundel is about a disc of radius 0.4 of the shield: " + sable);
        check(Painter.paint(new Arms(Division.PLAIN, Tincture.OR, Tincture.OR, Charge.NONE, Tincture.OR))[64 * 128 + 64] == (0xFF000000 | Tincture.OR.rgb), "no charge, plain field");
    }

    static void tincture() {
        check(Tinctures.problems(new Arms(Division.PLAIN, Tincture.AZURE, Tincture.AZURE, Charge.CROSS, Tincture.OR)).isEmpty(), "metal on colour is fine");
        check(Tinctures.problems(new Arms(Division.PLAIN, Tincture.OR, Tincture.OR, Charge.CROSS, Tincture.ARGENT)).size() == 1, "metal on metal is flagged");
        check(Tinctures.problems(new Arms(Division.PLAIN, Tincture.GULES, Tincture.GULES, Charge.STAR, Tincture.SABLE)).size() == 1, "colour on colour is flagged");
        check(Tinctures.problems(new Arms(Division.PALE, Tincture.GULES, Tincture.ARGENT, Charge.STAR, Tincture.SABLE)).isEmpty(), "a charge across metal and colour is the usual exception");
        check(Tinctures.problems(new Arms(Division.PLAIN, Tincture.GULES, Tincture.GULES, Charge.STAR, Tincture.GULES)).size() == 2, "a lost charge is flagged, and as colour on colour");
        check(Tinctures.problems(new Arms(Division.FESS, Tincture.OR, Tincture.OR, Charge.NONE, Tincture.OR)).size() == 1, "a division of one tincture is flagged");
        check(Tinctures.problems(new Arms(Division.PLAIN, Tincture.OR, Tincture.GULES, Charge.NONE, Tincture.OR)).isEmpty(), "no charge, no rule");
    }

    static void fit() {
        int[] wide = new int[400 * 100];
        java.util.Arrays.fill(wide, 0xFFFF0000);
        int[] out = Fit.toMap(wide, 400, 100);
        check(out.length == 16384, "fit gives 128 x 128");
        check(out[0] == 0 && out[127 * 128 + 127] == 0, "padding is transparent");
        check(out[64 * 128 + 64] == 0xFFFF0000, "the picture is centred");
        int rows = 0;
        for (int y = 0; y < 128; y++) {
            rows += out[y * 128 + 64] != 0 ? 1 : 0;
        }
        check(rows == 32, "a 4:1 image fills 32 rows: " + rows);
        int[] half = new int[2 * 2];
        half[0] = 0xFF000000;
        half[1] = 0xFFFFFFFF;
        half[2] = 0xFFFFFFFF;
        half[3] = 0xFF000000;
        int[] up = Fit.toMap(half, 2, 2);
        check(up[10 * 128 + 10] == 0xFF000000 && up[10 * 128 + 100] == 0xFFFFFFFF, "enlarging keeps hard edges");
        int[] two = new int[256 * 256];
        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 256; x++) {
                two[y * 256 + x] = (x + y) % 2 == 0 ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        int mid = Fit.toMap(two, 256, 256)[50 * 128 + 50] & 0xFF;
        check(mid > 100 && mid < 160, "shrinking averages: " + mid);
        check(Fit.toMap(new int[] {0x00FFFFFF}, 1, 1)[64 * 128 + 64] == 0, "a transparent source stays transparent");
        try {
            Fit.toMap(new int[3], 2, 2);
            check(false, "wrong length refused");
        } catch (IllegalArgumentException e) {
            check(true, "wrong length refused");
        }
    }

    static byte[] header(int w, int h) {
        byte[] b = new byte[64];
        System.arraycopy(PngGuard.SIGNATURE, 0, b, 0, 8);
        b[11] = 13;
        b[12] = 'I'; b[13] = 'H'; b[14] = 'D'; b[15] = 'R';
        b[16] = (byte) (w >>> 24); b[17] = (byte) (w >>> 16); b[18] = (byte) (w >>> 8); b[19] = (byte) w;
        b[20] = (byte) (h >>> 24); b[21] = (byte) (h >>> 16); b[22] = (byte) (h >>> 8); b[23] = (byte) h;
        return b;
    }

    static void guard() {
        long mb = 1 << 20;
        check(PngGuard.refusal(header(100, 100), 5000, mb, 2048, 4_194_304) == null, "a small PNG passes");
        check(PngGuard.refusal(header(2048, 2048), 5000, mb, 2048, 4_194_304) == null, "the largest size passes");
        check(PngGuard.refusal(header(2049, 10), 5000, mb, 2048, 4_194_304).contains("2049"), "too wide");
        check(PngGuard.refusal(header(10, 2049), 5000, mb, 2048, 4_194_304) != null, "too tall");
        check(PngGuard.refusal(header(2048, 2048), 5000, mb, 4096, 1_000_000) != null, "too many pixels");
        check(PngGuard.refusal(header(0, 5), 5000, mb, 2048, 4_194_304) != null, "no width");
        check(PngGuard.refusal(header(-1, 5), 5000, mb, 2048, 4_194_304) != null, "a header with the top bit set is refused");
        check(PngGuard.refusal(header(10, 10), mb + 1, mb, 2048, 4_194_304).contains("bytes"), "too large a file");
        byte[] bad = header(10, 10);
        bad[1] = 'X';
        check(PngGuard.refusal(bad, 5000, mb, 2048, 4_194_304).contains("signature"), "bad signature");
        byte[] noIhdr = header(10, 10);
        noIhdr[12] = 'X';
        check(PngGuard.refusal(noIhdr, 5000, mb, 2048, 4_194_304) != null, "no IHDR");
        check(PngGuard.refusal(new byte[10], 10, mb, 2048, 4_194_304) != null, "too short");
        for (String ok : new String[] {"arms.png", "_a-b.c.png", "A1.png"}) {
            check(PngGuard.validName(ok), "name ok: " + ok);
        }
        for (String bad2 : new String[] {"arms.PNG", "../x.png", "a/b.png", "a\\b.png", ".hidden.png", "-x.png", "x..png", "a b.png", "arms.png.exe", "a".repeat(65) + ".png", "", "é.png", "x.png\n"}) {
            check(!PngGuard.validName(bad2), "name refused: " + bad2);
        }
        check(!PngGuard.validName(null), "null name refused");
    }

    static void limiter() {
        IssueLimiter l = new IssueLimiter(2, 1000);
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        check(l.tryIssue(a, 0) == 0 && l.tryIssue(a, 10) == 0, "two are allowed");
        check(l.tryIssue(a, 20) == 980, "the third waits until the first leaves the window");
        check(l.tryIssue(b, 20) == 0, "another player has their own count");
        check(l.tryIssue(a, 1000) == 0, "after the window one more is allowed");
        check(l.tryIssue(a, 1005) > 0, "and then it is full again");
    }

    static void importing() throws IOException {
        Path dir = Files.createTempDirectory("heraldry-test");
        try {
            Path folder = Files.createDirectory(dir.resolve("import"));
            png(folder.resolve("ok.png"), 300, 200, 0xFF00FF00);
            Images.Loaded ok = Images.importFile(folder, "ok.png", 1 << 20, 2048, 4_194_304);
            check(ok.error() == null && ok.pixels().length == 16384, "a valid PNG imports: " + ok.error());
            check(ok.pixels()[64 * 128 + 64] == 0xFF00FF00, "the picture is in the middle");
            check(Images.importFile(folder, "missing.png", 1 << 20, 2048, 4_194_304).error().contains("no file"), "a missing file is refused");
            check(Images.importFile(folder, "../x.png", 1 << 20, 2048, 4_194_304).error() != null, "a path outside is refused by name");
            Files.writeString(dir.resolve("secret.png"), "secret");
            Files.createSymbolicLink(folder.resolve("link.png"), dir.resolve("secret.png"));
            check(Images.importFile(folder, "link.png", 1 << 20, 2048, 4_194_304).error().contains("plain file"), "a link out of the folder is refused");
            Files.writeString(folder.resolve("text.png"), "this is not a png at all, just a long enough line of text");
            check(Images.importFile(folder, "text.png", 1 << 20, 2048, 4_194_304).error().contains("signature"), "a text file is refused before decoding");
            png(folder.resolve("big.png"), 3000, 10, 0xFF000000);
            check(Images.importFile(folder, "big.png", 1 << 20, 2048, 4_194_304).error().contains("3000"), "an oversized image is refused by its header");
            check(Images.importFile(folder, "ok.png", 100, 2048, 4_194_304).error().contains("bytes"), "an oversized file is refused");
            byte[] cut = Files.readAllBytes(folder.resolve("ok.png"));
            Files.write(folder.resolve("cut.png"), java.util.Arrays.copyOf(cut, cut.length / 2));
            check(Images.importFile(folder, "cut.png", 1 << 20, 2048, 4_194_304).error() != null, "a cut-off PNG is refused");
            Files.createDirectory(folder.resolve("dir.png"));
            check(Images.importFile(folder, "dir.png", 1 << 20, 2048, 4_194_304).error() != null, "a folder is refused");
            String stored = Images.encode(ok.pixels());
            check(java.util.Arrays.equals(Images.decodeStored(stored).pixels(), ok.pixels()), "stored images round-trip exactly");
            check(Images.decodeStored("!!!").error() != null, "bad stored text is refused");
        } finally {
            try (var walk = Files.walk(dir)) {
                walk.sorted(java.util.Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
            }
        }
    }

    static void service() {
        FakeMaps maps = new FakeMaps();
        Map<UUID, Mem> data = new HashMap<>();
        Mem owners = new Mem();
        ArmsService svc = new ArmsService(u -> data.computeIfAbsent(u, k -> new Mem()), owners, () -> maps);
        UUID id = UUID.randomUUID();
        Player anna = player(id, "Anna");
        check(!svc.issue(anna).ok(), "no arms, no map");
        Arms arms = new Arms(Division.PALE, Tincture.AZURE, Tincture.ARGENT, Charge.CROSS, Tincture.OR);
        check(svc.setSimple(id, arms).ok(), "arms set");
        check(maps.pictures.isEmpty(), "setting arms makes no map until one is issued");
        check(svc.issue(anna).ok() && maps.given.size() == 1, "a map is issued");
        check(maps.given.get(0).equals("100|Arms of Anna|Arms of a player/Issued by Heraldry"), "name and lore: " + maps.given.get(0));
        check(svc.issue(anna).ok() && maps.pictures.size() == 1 && maps.given.get(1).startsWith("100|"), "a second issue reuses the map id");
        int[] before = maps.pictures.get(100).clone();
        check(svc.setSimple(id, new Arms(Division.FESS, Tincture.GULES, Tincture.OR, Charge.NONE, Tincture.OR)).message().contains("redrawn"), "changing arms redraws");
        check(!java.util.Arrays.equals(before, maps.pictures.get(100)), "the picture changed");
        int[] image = new int[16384];
        image[5] = 0xFF123456;
        check(svc.setImage(id, image).ok() && maps.pictures.get(100)[5] == 0xFF123456, "an imported image is drawn");
        ArmsStore.State st = svc.store(id).read();
        check(st.readable() && st.pixels()[5] == 0xFF123456, "the image comes back from storage (a restart)");
        check(svc.clear(id).ok() && maps.pictures.get(100)[5] == 0 && svc.store(id).read().none(), "clearing empties the map");
        check(svc.store(id).mapId().equals(Optional.of(100)), "the map id is kept");
        // a map id that the world no longer has: a new one is made, a foreign map is never written
        svc.setSimple(id, arms);
        maps.pictures.remove(100);
        check(svc.issue(anna).ok() && svc.store(id).mapId().equals(Optional.of(101)), "a vanished map is replaced by a new id");
        // a crash made the game hand Anna's id to Ben as well: Anna must not draw on Ben's map
        UUID benId = UUID.randomUUID();
        svc.setSimple(benId, arms);
        svc.store(benId).setMapId(101);
        owners.set("101", benId.toString());
        int[] bens = maps.pictures.get(101).clone();
        svc.setSimple(id, new Arms(Division.PALE, Tincture.GULES, Tincture.OR, Charge.NONE, Tincture.OR));
        check(java.util.Arrays.equals(bens, maps.pictures.get(101)), "a map id that went to another player is not redrawn");
        check(svc.issue(anna).ok() && !svc.store(id).mapId().equals(Optional.of(101)), "and the first player gets a new map");
        svc.setSimple(id, arms);
        // unreadable data is kept
        Mem bad = data.get(id);
        bad.set("arms", "weird:thing");
        String keep = bad.get("arms").orElseThrow();
        check(!svc.setSimple(id, arms).ok() && bad.get("arms").orElseThrow().equals(keep), "unreadable arms are not overwritten");
        check(!svc.clear(id).ok() && !svc.issue(anna).ok(), "unreadable arms are not cleared or issued");
        bad.set("arms", arms.encode());
        bad.set("v", "2");
        check(!svc.setSimple(id, arms).ok() && "2".equals(bad.get("v").orElse("")), "a newer version is not overwritten");
        // gap 1: a damaged map value is never overwritten
        UUID cy = UUID.randomUUID();
        Player cyP = player(cy, "Cy");
        svc.setSimple(cy, arms);
        data.get(cy).set("map", "not-a-number");
        int mapsBefore = maps.pictures.size();
        check(!svc.issue(cyP).ok() && "not-a-number".equals(data.get(cy).get("map").orElse("")) && maps.pictures.size() == mapsBefore,
                "a damaged map value is kept and no map is made");
        check(!svc.store(cy).setMapId(7) && "not-a-number".equals(data.get(cy).get("map").orElse("")), "setMapId refuses a damaged value");
        // gap 2: a failing redraw is reported, not thrown, and the arms stay stored
        UUID di = UUID.randomUUID();
        Player diP = player(di, "Di");
        svc.setSimple(di, arms);
        check(svc.issue(diP).ok(), "map for Di");
        maps.failDraw = true;
        ArmsService.Result r = svc.setSimple(di, new Arms(Division.FESS, Tincture.GULES, Tincture.OR, Charge.NONE, Tincture.OR));
        check(r.ok() && r.message().contains("could not be redrawn"), "a failed redraw is reported: " + r.message());
        check(!svc.issue(diP).ok(), "a failed draw on issue is a refusal, not an exception");
        maps.failDraw = false;
        // gap 3: when the owner entry cannot be stored, the retry reuses the map that was made
        UUID ed = UUID.randomUUID();
        Player edP = player(ed, "Ed");
        svc.setSimple(ed, arms);
        Mem flaky = new Mem() { boolean broken = true; @Override public void set(String k, String v) { if (broken) { broken = false; throw new IllegalStateException("disk"); } super.set(k, v); } };
        FakeMaps maps2 = new FakeMaps();
        Map<UUID, Mem> data2 = new HashMap<>();
        ArmsService svc2 = new ArmsService(u -> data2.computeIfAbsent(u, k -> new Mem()), flaky, () -> maps2);
        svc2.setSimple(ed, arms);
        check(!svc2.issue(edP).ok() && maps2.pictures.size() == 1, "a failed owner entry refuses once");
        check(svc2.issue(edP).ok() && maps2.pictures.size() == 1, "the retry reuses the map instead of wasting another");
        check(Text.clean("A\u0000b§c\n", 16).equals("Abc"), "text is cleaned");
    }
}
