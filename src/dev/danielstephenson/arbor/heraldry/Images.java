package dev.danielstephenson.arbor.heraldry;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Base64;
import javax.imageio.ImageIO;

/** Reading and writing PNG files and stored images (the only code here that touches files or the JDK's image decoder). */
final class Images {
    private Images() {}

    /** An outcome with pixels (128 x 128 ARGB) or a reason it was refused. */
    record Loaded(int[] pixels, String error) {
        static Loaded ok(int[] p) { return new Loaded(p, null); }
        static Loaded refused(String why) { return new Loaded(null, why); }
    }

    /** Imports {@code name} from {@code folder}: the name is checked, the real path must stay inside the folder, and size and header are checked before decoding. */
    static Loaded importFile(Path folder, String name, long maxBytes, int maxSide, long maxPixels) {
        if (!PngGuard.validName(name)) {
            return Loaded.refused("a file name uses letters, digits, '.', '-' and '_', starts with a letter, digit or '_', is at most 64 characters before a lower-case '.png', and names no folder");
        }
        try {
            Path root = folder.toRealPath();
            Path file = root.resolve(name);
            if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                return Loaded.refused("no file " + name + " in the import folder");
            }
            if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                    || !file.toRealPath().startsWith(root)) {
                return Loaded.refused(name + " is not a plain file inside the import folder");
            }
            long size = Files.size(file);
            byte[] head = new byte[24];
            int got = 0;
            try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                while (got < head.length) {
                    int n = in.read(head, got, head.length - got);
                    if (n < 0) {
                        break;
                    }
                    got += n;
                }
            }
            String why = PngGuard.refusal(got == head.length ? head : java.util.Arrays.copyOf(head, got), size, maxBytes, maxSide, maxPixels);
            if (why != null) {
                return Loaded.refused(why);
            }
            byte[] all = Files.readAllBytes(file);
            return decode(all, true);
        } catch (IOException | RuntimeException e) {
            return Loaded.refused("the file could not be read as an image (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** Decodes PNG bytes; {@code fit} scales to the map, otherwise the image must already be 128 x 128. */
    static Loaded decode(byte[] png, boolean fit) {
        try {
            ImageIO.setUseCache(false);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            if (img == null) {
                return Loaded.refused("the file is not an image the game's Java can read");
            }
            int w = img.getWidth();
            int h = img.getHeight();
            int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
            if (fit) {
                return Loaded.ok(Fit.toMap(argb, w, h));
            }
            if (w != Fit.SIDE || h != Fit.SIDE) {
                return Loaded.refused("a stored image is " + w + " x " + h + ", not 128 x 128");
            }
            return Loaded.ok(argb);
        } catch (IOException | RuntimeException e) {
            return Loaded.refused("the image could not be decoded (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** A 128 x 128 ARGB array as Base64 text of a PNG. */
    static String encode(int[] argb) {
        try {
            BufferedImage img = new BufferedImage(Fit.SIDE, Fit.SIDE, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, Fit.SIDE, Fit.SIDE, argb, 0, Fit.SIDE);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.setUseCache(false);
            ImageIO.write(img, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("cannot encode the image", e);
        }
    }

    static Loaded decodeStored(String base64) {
        try {
            return decode(Base64.getDecoder().decode(base64), false);
        } catch (IllegalArgumentException e) {
            return Loaded.refused("the stored image is not valid Base64");
        }
    }
}
