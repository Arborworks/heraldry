package dev.danielstephenson.arbor.heraldry;

/** Player-supplied text is untrusted: control characters are dropped and the length is capped. */
final class Text {
    private Text() {}

    static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < max; i++) {
            char c = s.charAt(i);
            if (!Character.isISOControl(c) && c != '§') {
                b.append(c);
            }
        }
        return b.toString().strip();
    }
}
