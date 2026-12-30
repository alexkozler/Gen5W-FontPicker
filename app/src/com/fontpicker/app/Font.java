package com.fontpicker.app;

import android.text.TextUtils;

import java.io.File;

/** A font, of the catalog or from a USB drive, as one line of text: id, family, category, license, weights, subsets. */
final class Font {
    /** What of a font is downloaded. The car's own backup fonts draw the other scripts. */
    private static final String SUBSETS = ",latin,latin-ext,cyrillic,cyrillic-ext,greek,greek-ext,vietnamese,korean,";

    /** How the id of one from a USB drive ends. No id of the catalog has a dot. */
    static final String USB = ".usb";

    final String id, family, category, license, line;
    private final String subsets;
    /** The weights used for regular and bold text; the same when the font has no bold. */
    final int regular, bold;
    /** Its files for those, while it is one on a USB drive; else null. */
    final File file, boldFile;

    Font(String line) {
        this(line, null, null);
    }

    Font(String line, File file, File boldFile) {
        String[] f = line.split("\t", -1);
        this.line = line;
        id = f[0];
        family = f[1];
        category = f[2];
        license = f[3];
        regular = nearest(f[4], 400);
        int b = nearest(f[4], 700);
        bold = b >= 600 ? b : regular;
        subsets = f[5];
        this.file = file;
        this.boldFile = boldFile;
    }

    static String line(String id, String family, String category, String license, Iterable<String> weights, Iterable<String> subsets) {
        StringBuilder s = new StringBuilder();
        for (String x : subsets) if (SUBSETS.contains("," + x + ",")) s.append(s.length() > 0 ? "," : "").append(x);
        return TextUtils.join("\t", new String[] {id, family, category, license, TextUtils.join(",", weights), s.toString()});
    }

    private static int nearest(String weights, int want) {
        int best = 0;
        for (String w : weights.split(",")) {
            int v = Integer.parseInt(w);
            if (best == 0 || Math.abs(v - want) < Math.abs(best - want)) best = v;
        }
        return best;
    }

    /** False for the factory's, and one from a USB drive. */
    boolean isGoogles() {
        return !id.isEmpty() && !id.endsWith(USB);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Font && id.equals(((Font) o).id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    /** For Google's address: the family with the weights given. */
    private String family(boolean both) {
        return family.replace(' ', '+') + ":" + regular + (both && bold != regular ? "," + bold : "");
    }

    String wholeUrl() {
        return Net.CSS + family(true) + "&subset=" + subsets;
    }

    /** Only the characters of text, in regular and bold: a few KB. */
    String sampleUrl(String text) {
        return Net.CSS + family(true) + "&text=" + Net.encode(text);
    }

    /** Family and weight of a font that namesUrl always asks for as well. */
    static final String KNOWN = "Roboto 400";

    /** Each font in regular, with the characters its name needs, in one request. */
    static String namesUrl(Iterable<Font> fonts) {
        StringBuilder f = new StringBuilder(KNOWN.replace(' ', ':')), t = new StringBuilder();
        for (Font x : fonts) {
            f.append('|').append(x.family(false));
            for (char c : x.family.toCharArray()) if (t.indexOf(String.valueOf(c)) < 0) t.append(c);
        }
        return Net.CSS + f + "&text=" + Net.encode(t.toString());
    }
}
