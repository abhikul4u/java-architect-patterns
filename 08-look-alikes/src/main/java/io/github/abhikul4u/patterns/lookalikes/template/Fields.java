package io.github.abhikul4u.patterns.lookalikes.template;

/** Field formatting shared by every bank format. Two rules: never inject, never truncate. */
public final class Fields {

    private Fields() {
    }

    /**
     * A CSV field that a spreadsheet can't execute. A merchant can name their business
     * {@code =HYPERLINK(...)}; opened in a spreadsheet, that cell would run. Fields starting with
     * {@code = + - @}, a tab or a carriage return get a leading apostrophe, and every field is quoted.
     */
    public static String csv(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    /** Left-aligned text, padded with spaces. Too long is an error: a cut account number pays a stranger. */
    public static String text(String value, int width, String name) {
        String v = value == null ? "" : value;
        if (v.length() > width) {
            throw new IllegalArgumentException(name + " is " + v.length() + " characters; the field holds " + width);
        }
        return v + " ".repeat(width - v.length());
    }

    /** Right-aligned digits, padded with zeros. Too long is an error: a cut amount pays the wrong sum. */
    public static String number(long value, int width, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " can't be negative");
        }
        String v = Long.toString(value);
        if (v.length() > width) {
            throw new IllegalArgumentException(name + " has " + v.length() + " digits; the field holds " + width);
        }
        return "0".repeat(width - v.length()) + v;
    }
}
