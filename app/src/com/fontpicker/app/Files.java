package com.fontpicker.app;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** Small files, whole. */
final class Files {
    private Files() {}

    static byte[] read(File f) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
            if (in.length() == 0) return read(new FileInputStream(f), 0); // (one of the kernel's has no length)
            byte[] b = new byte[(int) in.length()];
            in.readFully(b);
            return b;
        }
    }

    /** All of it; size is a guess. Closes it. */
    static byte[] read(InputStream from, int size) throws IOException {
        try (InputStream in = from) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(size, 32));
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    /** "" when it is not there. */
    static String text(File f) {
        try {
            return new String(read(f), "UTF-8").trim();
        } catch (IOException e) {
            return "";
        }
    }

    /** On the storage and complete before it takes f's name. */
    static void write(File f, byte[] b) throws IOException {
        File t = new File(f.getPath() + ".new");
        try (FileOutputStream out = new FileOutputStream(t)) {
            out.write(b);
            out.getFD().sync();
        }
        if (!t.renameTo(f)) throw new IOException("rename " + f);
    }

    static void delete(File f) {
        File[] in = f.listFiles();
        if (in != null) for (File x : in) delete(x);
        f.delete();
    }

    /** Only the newest files of a cache folder stay. */
    static void trim(File dir, int keep) {
        File[] all = dir.listFiles();
        if (all == null || all.length <= keep) return;
        final long[] at = new long[all.length];
        for (int i = 0; i < all.length; i++) at[i] = all[i].lastModified();
        long[] sorted = at.clone();
        Arrays.sort(sorted);
        long from = sorted[all.length - keep];
        for (int i = 0; i < all.length; i++) if (at[i] < from) delete(all[i]);
    }

    static String md5(byte[] b) {
        try {
            StringBuilder s = new StringBuilder();
            for (byte x : MessageDigest.getInstance("MD5").digest(b)) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            return s.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
