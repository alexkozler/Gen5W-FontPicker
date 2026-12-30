package com.fontpicker.app;

import java.util.Map;
import java.util.TreeMap;

/**
 * A font file: what it measures, and a copy of it that takes the room the factory font takes. The screens are laid out for the
 * factory font, so another one gets its line height, and is made a little smaller when its letters are wider. Apps cut off what
 * hangs out of the line: letters with long tails are moved up in it, and made smaller when that is not enough.
 */
final class Ttf {
    /** Text as it is on the car's screens, to compare widths. */
    private static final String TYPICAL = "Navigation Media Phone Settings Bluetooth Climate 0123456789 etaoin shrdlu ETAOIN SHRDLU";
    private static final String LETTERS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    /** The smallest a wide font is made, and one with long tails. */
    private static final float SMALLEST = 0.88f, SMALLEST_TAILS = 0.8f;
    /** The furthest letters are moved up before they are made smaller, and what is too little to see: in parts of the size. */
    private static final float LIFT = 0.15f, UNSEEN = 0.01f;
    /** Tables a changed size makes wrong, or that only a variable font or a printer needs. */
    private static final String DROP = "VDMX hdmx LTSH DSIG fvar gvar avar cvar HVAR MVAR STAT";

    static final class Bad extends Exception {
        /** The text that says why. */
        final int why;

        Bad(int why) {
            this.why = why;
        }
    }

    private final byte[] b;
    /** Name to place and length. */
    private final Map<String, int[]> tables = new TreeMap<>();
    private final int upm, cmap;

    Ttf(byte[] b) throws Bad {
        this.b = b;
        try {
            int kind = i32(0);
            if (kind != 0x00010000 && kind != 0x74727565) throw new Bad(R.string.err_kind); // (what is drawn another way cannot be fitted)
            int n = u16(4);
            for (int i = 0; i < n; i++) {
                int e = 12 + 16 * i, at = i32(e + 8), len = i32(e + 12);
                if (at < 0 || len < 0 || at > b.length - len) throw new Bad(R.string.err_damaged);
                tables.put(new String(b, e, 4, "ISO-8859-1"), new int[] {at, len});
            }
            if (!tables.containsKey("glyf")) throw new Bad(R.string.err_kind);
            upm = u16(at("head") + 18);
            if (upm < 16) throw new Bad(R.string.err_damaged);
            cmap = findCmap();
            // (a sign it does not have comes from Android's other fonts)
            for (char c = '0'; c <= 'z'; c++) if (Character.isLetterOrDigit(c) && glyph(c) == 0) throw new Bad(R.string.err_letters);
        } catch (IndexOutOfBoundsException | java.io.UnsupportedEncodingException e) {
            throw new Bad(R.string.err_damaged);
        }
    }

    private int u16(int p) {
        return (b[p] & 255) << 8 | b[p + 1] & 255;
    }

    private int i32(int p) {
        return u16(p) << 16 | u16(p + 2);
    }

    private int at(String table) throws Bad {
        int[] t = tables.get(table);
        if (t == null) throw new Bad(R.string.err_damaged);
        return t[0];
    }

    /** The character map for Unicode: the full one if there is one. */
    private int findCmap() throws Bad {
        int c = at("cmap"), n = u16(c + 2), found = 0;
        for (int i = 0; i < n; i++) {
            int platform = u16(c + 4 + 8 * i), encoding = u16(c + 6 + 8 * i), sub = c + i32(c + 8 + 8 * i), format = u16(sub);
            if (platform != 0 && (platform != 3 || encoding != 1 && encoding != 10)) continue;
            if (format == 12) return sub;
            if (format == 4) found = sub;
        }
        if (found == 0) throw new Bad(R.string.err_letters);
        return found;
    }

    private int glyph(int c) {
        if (u16(cmap) == 12) {
            for (int i = 0, n = i32(cmap + 12); i < n; i++) {
                int g = cmap + 16 + 12 * i;
                if (c >= i32(g) && c <= i32(g + 4)) return i32(g + 8) + c - i32(g);
            }
            return 0;
        }
        int twice = u16(cmap + 6), ends = cmap + 14;
        for (int i = 0; i < twice; i += 2) {
            if (c > u16(ends + i)) continue;
            int start = u16(ends + 2 + twice + i), delta = u16(ends + 2 + 2 * twice + i), r = ends + 2 + 3 * twice + i, range = u16(r);
            if (c < start) return 0;
            if (range == 0) return c + delta & 0xffff;
            int g = u16(r + range + 2 * (c - start));
            return g == 0 ? 0 : g + delta & 0xffff;
        }
        return 0;
    }

    /** How wide typical text is, in parts of the font's size. */
    float width() throws Bad {
        int last = u16(at("hhea") + 34) - 1, hmtx = at("hmtx");
        long sum = 0;
        for (char c : TYPICAL.toCharArray()) sum += u16(hmtx + 4 * Math.min(last, glyph(c)));
        return (float) sum / upm / TYPICAL.length();
    }

    /** How far below and above the line's foot the letters go, in parts of the font's size. */
    private float[] reach(String letters) throws Bad {
        int loca = at("loca"), glyf = at("glyf");
        boolean wide = u16(at("head") + 50) != 0;
        float low = 0, high = 0;
        try {
            for (char c : letters.toCharArray()) {
                int g = glyph(c), from = wide ? i32(loca + 4 * g) : 2 * u16(loca + 2 * g), to = wide ? i32(loca + 4 * g + 4) : 2 * u16(loca + 2 * g + 2);
                if (from == to) continue; // (nothing to see)
                low = Math.max(low, -(float) (short) u16(glyf + from + 4) / upm);
                high = Math.max(high, (float) (short) u16(glyf + from + 8) / upm);
            }
        } catch (IndexOutOfBoundsException e) {
            throw new Bad(R.string.err_damaged);
        }
        return new float[] {low, high};
    }

    /** Do lines of text take the same room above and below in both? */
    boolean sameLine(Ttf f) throws Bad {
        int v = at("hhea"), fv = f.at("hhea");
        for (int i = 4; i < 10; i += 2) if (Math.abs((float) (short) u16(v + i) / upm - (float) (short) f.u16(fv + i) / f.upm) > 0.01f) return false;
        return true;
    }

    /** How much smaller this font (its regular) is made to be as wide as the factory's: 1 for not at all. */
    float scale(Ttf factory) throws Bad {
        return Math.max(SMALLEST, Math.min(1, factory.width() / width()));
    }

    /** How letters get into a line: their size, how far they are moved up, and whether tails still hang out of it. */
    static final class Fit {
        final float scale, lift;
        final boolean cut;

        Fit(float scale, float lift, boolean cut) {
            this.scale = scale;
            this.lift = lift;
            this.cut = cut;
        }

        boolean changes() {
            return scale != 1 || lift != 0;
        }
    }

    /** For this font's line: scale is what the others' width asks for, null a bold there is not. */
    Fit fit(float scale, Ttf... others) throws Bad {
        int v = at("hhea");
        float[] own = reach(LETTERS);
        float above = Math.max(own[1], (float) (short) u16(v + 4) / upm), below = Math.max(own[0], -(float) (short) u16(v + 6) / upm);
        float low = 0, high = 0;
        for (Ttf t : others) {
            if (t == null) continue;
            float[] r = t.reach(LETTERS);
            low = Math.max(low, r[0]);
            high = Math.max(high, r[1]);
        }
        float s = Math.min(scale, Math.min((below + LIFT) / low, (above + below) / (low + high)));
        s = Math.max(s, Math.min(scale, SMALLEST_TAILS));
        float out = s * low - below, lift = Math.min(Math.max(0, out), above - s * high); // (below 0: down, for very tall ones)
        return new Fit(s, Math.abs(lift) < UNSEEN ? 0 : lift, out - lift > UNSEEN);
    }

    /** The font at that size, in the factory font's line. */
    byte[] fitted(Ttf factory, Fit fit) throws Bad {
        int size = Math.min(16384, Math.round(upm / fit.scale)), total = 0;
        Map<String, int[]> keep = new TreeMap<>(tables);
        for (String t : DROP.split(" ")) keep.remove(t);
        for (int[] t : keep.values()) total += t[1] + 3 & ~3;
        int n = keep.size(), at = 12 + 16 * n, high = Integer.highestOneBit(n), i = 0;
        Ttf out = new Ttf(this, new byte[at + total]);
        System.arraycopy(b, 0, out.b, 0, 4);
        out.put16(4, n);
        out.put16(6, 16 * high);
        out.put16(8, Integer.numberOfTrailingZeros(high));
        out.put16(10, 16 * (n - high));
        for (Map.Entry<String, int[]> t : keep.entrySet()) {
            int from = t.getValue()[0], len = t.getValue()[1];
            System.arraycopy(b, from, out.b, at, len);
            out.tables.put(t.getKey(), new int[] {at, len});
            at += len + 3 & ~3;
        }
        out.lines(factory, size, Math.round(fit.lift * size));
        for (Map.Entry<String, int[]> t : out.tables.entrySet()) {
            int e = 12 + 16 * i++, from = t.getValue()[0], len = t.getValue()[1];
            for (int k = 0; k < 4; k++) out.b[e + k] = (byte) t.getKey().charAt(k);
            out.put32(e + 4, out.sum(from, len));
            out.put32(e + 8, from);
            out.put32(e + 12, len);
        }
        out.put32(out.at("head") + 8, 0xB1B0AFBA - out.sum(0, out.b.length));
        return out.b;
    }

    /** An empty one to fill. */
    private Ttf(Ttf like, byte[] b) {
        this.b = b;
        upm = like.upm;
        cmap = 0;
    }

    private void lines(Ttf f, int size, int lift) throws Bad {
        int head = at("head"), hhea = at("hhea"), fh = f.at("head"), fv = f.at("hhea");
        float r = (float) size / f.upm;
        // (letters move up when the line is said to start and end that much lower)
        int up = Math.round((short) f.u16(fv + 4) * r) - lift, down = Math.round((short) f.u16(fv + 6) * r) - lift, gap = Math.round((short) f.u16(fv + 8) * r);
        put32(head + 8, 0); // the sum of all, last
        put16(head + 18, size);
        put16(head + 38, Math.round((short) f.u16(fh + 38) * r) - lift);
        put16(head + 42, Math.round((short) f.u16(fh + 42) * r) - lift);
        put16(hhea + 4, up);
        put16(hhea + 6, down);
        put16(hhea + 8, gap);
        int[] os2 = tables.get("OS/2");
        if (os2 == null || os2[1] < 78) return;
        put16(os2[0] + 68, up);
        put16(os2[0] + 70, down);
        put16(os2[0] + 72, gap);
        put16(os2[0] + 74, up);
        put16(os2[0] + 76, -down);
    }

    private void put16(int p, int v) {
        b[p] = (byte) (v >> 8);
        b[p + 1] = (byte) v;
    }

    private void put32(int p, int v) {
        put16(p, v >> 16);
        put16(p + 2, v);
    }

    private int sum(int from, int len) {
        int s = 0;
        for (int p = from; p < from + len; p += 4) s += i32(p);
        return s;
    }
}
