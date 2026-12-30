package com.fontpicker.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The fonts on the USB drives: the .ttf files at the top of each. Nothing on a drive stays open, and Android's font code never
 * gets a file that is on one: Android ends an app that holds one when the drive goes.
 */
final class Usb {
    static final String TTF = ".ttf";

    /** As it was when it was read. */
    static final class State {
        /** There is one, with or without fonts. */
        final boolean drive;
        final List<Font> fonts = new ArrayList<>();

        State(boolean drive) {
            this.drive = drive;
        }
    }

    /** What was read of each file before, by its path, size and time. */
    private static Map<String, Face> known = new HashMap<>();
    /** Told on the main thread when a drive came or went. */
    private static Runnable eye;
    private static boolean started;

    private Usb() {}

    /** From now on r is told, instead of the one before; null for nobody. On the main thread. */
    static void watch(Runnable r) {
        eye = r;
        if (started || r == null) return;
        started = true;
        Thread t = new Thread("drives") {
            @Override
            public void run() {
                try {
                    drives();
                } catch (Exception e) {
                    android.util.Log.w("FontPicker", "USB drives are only looked for when the app opens", e);
                }
            }
        };
        t.setDaemon(true);
        t.start();
    }

    /**
     * Sleeps until the kernel says that something was mounted or unmounted. Android's own word can come before the drive is where
     * apps can read it. (Os.poll is hidden in Android 4.4.)
     */
    private static void drives() throws Exception {
        try (FileInputStream in = new FileInputStream("/proc/mounts")) {
            Class<?> one = Class.forName("libcore.io.StructPollfd"), k = Class.forName("libcore.io.OsConstants");
            Object os = Class.forName("libcore.io.Libcore").getField("os").get(null), fd = one.newInstance(), fds = Array.newInstance(one, 1);
            one.getField("fd").set(fd, in.getFD());
            one.getField("events").setShort(fd, (short) (k.getField("POLLERR").getInt(null) | k.getField("POLLPRI").getInt(null)));
            Array.set(fds, 0, fd);
            Method poll = Class.forName("libcore.io.Os").getMethod("poll", fds.getClass(), int.class);
            for (List<String> had = mounted(); ; ) {
                poll.invoke(os, fds, -1);
                List<String> now = mounted();
                if (now.equals(had)) continue; // (something else was)
                had = now;
                Work.main(() -> {
                    if (eye != null) eye.run();
                });
            }
        }
    }

    /** Where the drives are. */
    private static List<String> mounted() {
        List<String> r = new ArrayList<>();
        for (String l : Files.text(new File("/proc/mounts")).split("\n")) {
            String[] f = l.split(" ");
            if (f.length > 1 && f[1].startsWith("/storage/usb") && !r.contains(f[1])) r.add(f[1]);
        }
        return r;
    }

    /** Off the main thread, one at a time. */
    static State read() {
        List<String> drives = mounted();
        State s = new State(!drives.isEmpty());
        Map<String, Face> read = new HashMap<>();
        Map<String, List<Face>> families = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String d : drives) {
            File[] all = new File(d).listFiles();
            if (all == null) continue;
            java.util.Arrays.sort(all);
            for (File f : all) {
                String n = f.getName().toLowerCase(Locale.US);
                if (!n.endsWith(TTF) || n.startsWith(".") || !f.isFile()) continue; // (a Mac leaves a "._" file with each)
                String stamp = f.getPath() + " " + f.length() + " " + f.lastModified();
                Face face = known.get(stamp);
                if (face == null) face = Face.of(f);
                read.put(stamp, face);
                List<Face> l = families.get(face.family);
                if (l == null) families.put(face.family, l = new ArrayList<>());
                l.add(face);
            }
        }
        known = read;
        for (List<Face> l : families.values()) add(s.fonts, l);
        return s;
    }

    /** A family's files as one font; as another one what only has the same name. */
    private static void add(List<Font> to, List<Face> all) {
        Map<Integer, Face> weights = new TreeMap<>();
        List<Face> others = new ArrayList<>();
        // upright ones, unless there are none; and files of one weight before those with all weights in one, of which Android 4.4
        // only knows the first
        for (int pass = 0; pass < 4 && (pass != 2 || weights.isEmpty()); pass++) {
            for (Face f : all) {
                if (f.italic != pass > 1 || f.variable != (pass % 2 == 1)) continue;
                Face had = weights.get(f.weight);
                if (had == null) weights.put(f.weight, f);
                else if (had.variable == f.variable && had.print != f.print) others.add(f);
            }
        }
        String family = all.get(0).family, id = family.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "-");
        List<String> w = new ArrayList<>();
        for (int x : weights.keySet()) w.add(String.valueOf(x));
        String rest = Font.line("", family, "", "", w, Collections.<String>emptyList());
        Font f = new Font(rest);
        Face r = weights.get(f.regular), b = weights.get(f.bold);
        id = id.substring(0, Math.min(40, id.length())) + "-" + Integer.toHexString(31 * r.print + b.print) + Font.USB;
        to.add(new Font(id + rest, r.file, b.file));
        if (!others.isEmpty()) add(to, others);
    }
}
