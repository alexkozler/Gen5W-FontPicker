package com.fontpicker.app;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What a font file says of itself. Only a few KB of it are read. */
final class Face {
    /** Those are fonts of their own, though the file may call them a style of the family. */
    private static final Pattern WIDTH = Pattern.compile("(?i)\\b\\w*(condensed|compressed|narrow|expanded|extended)\\b");

    final File file;
    final String family;
    final int weight;
    final boolean italic, variable;
    /** The same for copies of a file, whatever they are called, and another one for any other. */
    final int print;

    private Face(File file, int print, String family, int weight, boolean italic, boolean variable) {
        this.file = file;
        this.print = print;
        this.family = family;
        this.weight = weight;
        this.italic = italic;
        this.variable = variable;
    }

    /** One that cannot be read goes by the name of its file: the owner sees that it was found, and why it is no good. */
    static Face of(File f) {
        try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
            return read(f, in);
        } catch (IOException | RuntimeException e) {
            String n = f.getName(), name = plain(n.substring(0, n.length() - Usb.TTF.length()));
            return new Face(f, (n + f.length() + " " + f.lastModified()).hashCode(), name.isEmpty() ? n : name, 400, false, false);
        }
    }

    private static Face read(File f, RandomAccessFile in) throws IOException {
        in.seek(4);
        byte[] dir = new byte[16 * in.readUnsignedShort()];
        in.seek(12);
        in.readFully(dir);
        byte[] name = null, os2 = null;
        boolean variable = false;
        for (int i = 0; i < dir.length; i += 16) {
            String t = new String(dir, i, 4, "ISO-8859-1");
            if (t.equals("name")) name = table(in, dir, i);
            else if (t.equals("OS/2")) os2 = table(in, dir, i);
            else if (t.equals("fvar")) variable = true;
        }
        // 16 and 17: the family with all its weights, and which of them this is. 1 has no more than regular and bold
        String family = text(name, 16), style = text(name, 17);
        if (family.isEmpty()) family = text(name, 1);
        else {
            Matcher m = WIDTH.matcher(style);
            if (m.find()) family += " " + m.group();
        }
        if (family.isEmpty()) throw new IOException("no name");
        int weight = os2 == null ? 400 : u16(os2, 4), is = os2 == null ? 0 : u16(os2, 62);
        if (weight < 10) weight *= 100; // (some old ones count from 1 to 9)
        if ((is & 32) != 0 && weight < 600) weight = 700;
        // (the list of a file's parts has a checksum of each)
        return new Face(f, 31 * Arrays.hashCode(dir) + (int) in.length(), family, weight == 0 ? 400 : weight, (is & 1) != 0, variable);
    }

    private static byte[] table(RandomAccessFile in, byte[] dir, int i) throws IOException {
        int len = u16(dir, i + 12) << 16 | u16(dir, i + 14);
        if (len < 0 || len > 1 << 18) throw new IOException("size");
        byte[] b = new byte[len];
        in.seek((long) u16(dir, i + 8) << 16 | u16(dir, i + 10));
        in.readFully(b);
        return b;
    }

    private static int u16(byte[] b, int p) {
        return (b[p] & 255) << 8 | b[p + 1] & 255;
    }

    /** The English one if there is one; "" for none. */
    private static String text(byte[] name, int id) throws IOException {
        String found = "";
        for (int i = 0, n = u16(name, 2), best = 0; i < n; i++) {
            int r = 6 + 12 * i, platform = u16(name, r), language = u16(name, r + 4);
            if (u16(name, r + 6) != id) continue;
            int good = platform == 3 && language == 0x409 ? 3 : platform == 1 && language == 0 ? 2 : 1;
            if (good <= best) continue;
            best = good;
            found = new String(name, u16(name, 4) + u16(name, r + 10), u16(name, r + 8), platform == 1 ? "ISO-8859-1" : "UTF-16BE");
        }
        return plain(found);
    }

    /** On one line, without what cannot be seen. */
    private static String plain(String s) {
        return s.replaceAll("[\\p{Cntrl}\\p{Cf}\\s]+", " ").trim();
    }
}
