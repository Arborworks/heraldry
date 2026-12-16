package dev.danielstephenson.arbor.heraldry;

/** Checks a PNG's size and header before anything decodes it. Pure code. */
final class PngGuard {
    static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private PngGuard() {}

    /**
     * Returns null when the file may be decoded, else the reason it is refused.
     *
     * @param head    at least the first 24 bytes of the file (more is fine)
     * @param size    the file's size in bytes
     * @param maxBytes largest file
     * @param maxSide  largest width or height
     * @param maxPixels largest width times height
     */
    static String refusal(byte[] head, long size, long maxBytes, int maxSide, long maxPixels) {
        if (size > maxBytes) {
            return "the file is " + size + " bytes; at most " + maxBytes + " are accepted";
        }
        if (size < 33 || head.length < 24) {
            return "the file is too short to be a PNG image";
        }
        for (int i = 0; i < SIGNATURE.length; i++) {
            if (head[i] != SIGNATURE[i]) {
                return "the file is not a PNG image (wrong signature)";
            }
        }
        if (head[12] != 'I' || head[13] != 'H' || head[14] != 'D' || head[15] != 'R') {
            return "the file is not a valid PNG image (no header)";
        }
        long w = readInt(head, 16);
        long h = readInt(head, 20);
        if (w < 1 || h < 1) {
            return "the image has no size";
        }
        if (w > maxSide || h > maxSide) {
            return "the image is " + w + " x " + h + " pixels; at most " + maxSide + " x " + maxSide + " are accepted";
        }
        if (w * h > maxPixels) {
            return "the image has " + w * h + " pixels; at most " + maxPixels + " are accepted";
        }
        return null;
    }

    static long readInt(byte[] b, int at) {
        return ((long) (b[at] & 0xFF) << 24) | ((b[at + 1] & 0xFF) << 16) | ((b[at + 2] & 0xFF) << 8) | (b[at + 3] & 0xFF);
    }

    /** Whether a file name may be imported: letters, digits, dot, dash, underscore; starts with a letter, digit or underscore; lower-case {@code .png}; at most 64 characters before it; no folder. */
    static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9_][A-Za-z0-9._-]{0,63}\\.png") && !name.contains("..");
    }
}
