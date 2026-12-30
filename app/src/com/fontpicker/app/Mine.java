package com.fontpicker.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The fonts on this unit. /data/fontpicker/fonts/&lt;id&gt; is a downloaded one; /data/fontpicker/set is the one LivePatch makes
 * the head unit's (bin/lp-font.sh reads it); /dev/fontpicker/samples/&lt;id&gt; is one that was only looked at, with few
 * characters: in memory, so that looking around writes nothing to the storage.
 */
final class Mine {
    static final int MAX = 5;
    private static final int LARGEST = 16 << 20;
    /** In the folder of a font that is to be deleted: see read. */
    private static final String LEAVES = "leaves";
    /** bin/act.sh makes them, for this app. */
    static final File FONTS = new File("/data/fontpicker/fonts"), SET = new File("/data/fontpicker/set"), MEMORY = new File("/dev/fontpicker");
    private static final File SAMPLES = new File(MEMORY, "samples");
    /** All that the screen shows of a sample, and what a font has to have. */
    private static final String SAMPLE = "°·" + ascii();
    private static final String SYSTEM = "/system/fonts/Mobis-Regular.ttf";
    /**
     * The home screen's own font file. Kia's home screen and home settings use it, in a lower line than the rest of a Kia has;
     * in the other brands' the line is the same or the file is never opened.
     */
    private static final String HOME_APP = "/system/app/Launcher_WP3.apk", HOME_FONT = "assets/fonts/CubeN.ttf";
    /** The factory font, copied there by the package's postinstall. */
    static final File STOCK = new File(Root.PACKAGE + "stock/Regular.ttf");

    /** A font's two files, made to fit the head unit. */
    static final class Item {
        final Font font;
        /** Of the regular file. */
        final String md5;
        /** How much wider than the factory font text still is, in percent. */
        final int wider;
        /** Tails of letters hang out of the line. */
        final boolean cut;
        /** Saved by a version before 1.0.1, which did not look at tails. */
        private final boolean old;
        /** The head unit has it, and it would fit better if it was applied again. */
        boolean again;
        final File regular, bold;

        Item(File dir) throws IOException {
            String[] l = Files.text(new File(dir, "info")).split("\n");
            if (l.length < 2) throw new IOException("no info in " + dir);
            String[] m = l[1].split(" ");
            font = new Font(l[0]);
            md5 = m[0];
            wider = Integer.parseInt(m[1]);
            old = m.length < 3;
            cut = !old && m[2].equals("1");
            regular = new File(dir, "Regular.ttf");
            File b = new File(dir, "Bold.ttf");
            bold = b.exists() ? b : regular; // (kept once when they are the same)
        }

        Item(Font factory) {
            font = factory;
            md5 = "factory";
            wider = 0;
            old = cut = false;
            regular = STOCK.exists() ? STOCK : new File(SYSTEM);
            bold = null; // (Android thickens the regular one: this is only to look at)
        }
    }

    /** As it was when it was read. now, next: the md5 of the font in use, and of the one from the next restart on. */
    static final class State {
        final List<Item> items = new ArrayList<>();
        String now = "", next = "", job = "";

        Item find(Font f) {
            for (Item i : items) if (i.font.id.equals(f.id)) return i;
            return null;
        }
    }

    private final Context c;
    private final Item factory;
    private String stockMd5;

    Mine(Context c, Font factory) {
        this.c = c;
        this.factory = new Item(factory);
    }

    private static String ascii() {
        StringBuilder s = new StringBuilder();
        for (char x = ' '; x <= '~'; x++) s.append(x);
        return s.toString();
    }

    synchronized State read() throws IOException, Root.Refused {
        State s = new State();
        s.job = Job.find(); // (first: when it is over, "next" has what it did)
        s.next = Root.act("open");
        if (stockMd5 == null) stockMd5 = Files.md5(Files.read(factory.regular));
        s.now = Files.md5(Files.read(new File(SYSTEM)));
        if (s.now.equals(stockMd5)) s.now = factory.md5;
        s.items.add(factory);
        File[] dirs = FONTS.listFiles();
        if (dirs != null) {
            java.util.Arrays.sort(dirs);
            for (File d : dirs) {
                try {
                    Item i = new Item(d);
                    File leaves = new File(d, LEAVES);
                    if (leaves.exists() && !i.md5.equals(s.next)) {
                        Files.delete(d);
                        continue;
                    }
                    if (s.job.isEmpty()) leaves.delete(); // the change to the factory font did not go through
                    if (i.old) i = renew(i, i.md5.equals(s.now) || i.md5.equals(s.next) || i.md5.equals(chosen()));
                    s.items.add(i);
                } catch (IOException | RuntimeException e) {
                    Files.delete(d); // a download that was cut off
                }
            }
        }
        return s;
    }

    /** What a font looks like: from its download, from an earlier look, or from the internet. */
    Item sample(Font f) throws IOException, Ttf.Bad {
        try {
            Item i = new Item(new File(SAMPLES, f.id));
            if (i.old) throw new IOException("old");
            return i;
        } catch (IOException e) {
            Item i = f.file == null ? fetch(f, f.sampleUrl(SAMPLE), SAMPLES) : fit(f, whole(f.file), f.bold == f.regular ? null : whole(f.boldFile), SAMPLES);
            Files.trim(SAMPLES, f.file == null ? 10 : 3); // (one from a drive is there with all its letters)
            return i;
        }
    }

    /** Puts it with the fonts on this unit. */
    Item add(Font f) throws IOException, Ttf.Bad {
        if (f.file == null) return fetch(f, f.wholeUrl(), FONTS);
        Item s = sample(f); // (the drive may be out by now)
        return save(f, Files.read(s.regular), s.bold == s.regular ? null : Files.read(s.bold), s.wider, s.cut, FONTS);
    }

    /** A file on a USB drive. */
    private static byte[] whole(File f) throws IOException, Ttf.Bad {
        if (f.length() > LARGEST) throw new Ttf.Bad(R.string.err_large);
        try {
            return Files.read(f);
        } catch (IOException e) {
            throw new Ttf.Bad(R.string.err_usb);
        }
    }

    private Item fetch(Font f, String css, File to) throws IOException, Ttf.Bad {
        Map<String, String> faces = Net.faces(css);
        String r = faces.get(f.family + " " + f.regular), b = faces.get(f.family + " " + f.bold);
        if (r == null || b == null) throw new Net.BadReply("weights");
        return fit(f, Net.get(r, LARGEST), f.bold == f.regular ? null : Net.get(b, LARGEST), to);
    }

    /** b: null when bold text has the regular letters. */
    private Item fit(Font f, byte[] r, byte[] b, File to) throws IOException, Ttf.Bad {
        Ttf stock = new Ttf(Files.read(factory.regular)), regular = new Ttf(r);
        return fit(f, stock, regular.scale(stock), regular, b == null ? null : new Ttf(b), to);
    }

    private Item fit(Font f, Ttf stock, float scale, Ttf regular, Ttf bold, File to) throws IOException, Ttf.Bad {
        Ttf.Fit x = stock.fit(scale, regular, bold);
        int wider = Math.max(0, Math.round(100 * (regular.width() * x.scale / stock.width() - 1)));
        return save(f, regular.fitted(stock, x), bold == null ? null : bold.fitted(stock, x), wider, x.cut, to);
    }

    /**
     * Fits one saved by an older version anew. One that the head unit has stays as it is until it is applied again.
     * Whatever goes wrong, the font is still there as it was.
     */
    private Item renew(Item i, boolean used) {
        try {
            Ttf stock = new Ttf(Files.read(factory.regular)), regular = new Ttf(Files.read(i.regular)), bold = i.bold == i.regular ? null : new Ttf(Files.read(i.bold));
            Ttf.Fit x = stock.fit(1, regular, bold); // (its width was seen to)
            i.again = used && x.changes();
            if (i.again) return i;
            if (x.changes()) return fit(i.font, stock, 1, regular, bold, FONTS);
            File dir = new File(FONTS, i.font.id);
            Files.write(new File(dir, "info"), info(i.font, i.md5, i.wider, x.cut));
            return new Item(dir);
        } catch (IOException | Ttf.Bad | RuntimeException e) {
            return i;
        }
    }

    private Item save(Font f, byte[] r, byte[] b, int wider, boolean cut, File to) throws IOException, Ttf.Bad {
        // (whole before it is in its place, where a rename puts it: the same storage)
        File dir = new File(to, f.id), part = new File(to == SAMPLES ? MEMORY : c.getCacheDir(), "part-" + f.id);
        try {
            Files.delete(part);
            part.mkdirs();
            Files.write(new File(part, "Regular.ttf"), r);
            if (b != null) Files.write(new File(part, "Bold.ttf"), b);
            Files.write(new File(part, "info"), info(f, Files.md5(r), wider, cut));
            if (!draws(new Item(part))) throw new Ttf.Bad(R.string.err_draw);
            Files.delete(dir);
            if (!part.renameTo(dir)) throw new IOException("rename");
        } finally {
            Files.delete(part);
        }
        return new Item(dir);
    }

    /** What Item reads. */
    private static byte[] info(Font f, String md5, int wider, boolean cut) throws IOException {
        return (f.line + "\n" + md5 + " " + wider + (cut ? " 1" : " 0")).getBytes("UTF-8");
    }

    private static boolean draws(Item i) {
        for (File f : new File[] {i.regular, i.bold}) {
            Paint p = new Paint();
            try {
                p.setTypeface(Typeface.createFromFile(f));
            } catch (RuntimeException e) {
                return false;
            }
            p.setTextSize(24);
            Bitmap b = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
            new Canvas(b).drawText("H", 4, 28, p);
            int[] px = new int[32 * 32];
            b.getPixels(px, 0, 32, 0, 0, 32, 32);
            int any = 0;
            for (int x : px) any |= x;
            if (any == 0) return false;
        }
        return true;
    }

    /** From the unit. The one that the next restart would use goes when NEMESIS has gone back to the factory font: that job's number. */
    synchronized String delete(Item i, boolean chosen) throws IOException, Root.Refused {
        File dir = new File(FONTS, i.font.id);
        if (chosen) {
            Files.write(new File(dir, LEAVES), new byte[0]);
            return use(factory);
        }
        Files.delete(dir);
        return "";
    }

    /** Has LivePatch build the head unit's font files anew; they are used from the next restart. The job's number. */
    synchronized String use(Item i) throws IOException, Root.Refused {
        choose(i.again ? renew(i, false) : i);
        return Root.act("apply").replaceAll("[^0-9]", "");
    }

    /** "on" is last: with it the choice is made, and its md5s tell whether the files are whole. */
    private void choose(Item i) throws IOException {
        File on = new File(SET, "on");
        if (i == factory) {
            Files.delete(on); // (first: the others mean nothing without it)
            for (String f : new String[] {"Regular.ttf", "Bold.ttf", "Home.ttf"}) Files.delete(new File(SET, f));
            return;
        }
        byte[] r = Files.read(i.regular), b = Files.read(i.bold), h = home(r);
        File home = new File(SET, "Home.ttf");
        Files.write(new File(SET, "Regular.ttf"), r);
        Files.write(new File(SET, "Bold.ttf"), b);
        if (h == null) Files.delete(home);
        else Files.write(home, h);
        Files.write(on, (Files.md5(r) + " " + Files.md5(b) + (h == null ? "" : " " + Files.md5(h)) + "\n").getBytes("UTF-8"));
    }

    /** The font in the line of the home screen's own; null where that is the line it has already. */
    private byte[] home(byte[] regular) {
        try (ZipFile apk = new ZipFile(HOME_APP)) {
            ZipEntry e = apk.getEntry(HOME_FONT);
            if (e == null) return null;
            Ttf own = new Ttf(Files.read(apk.getInputStream(e), (int) e.getSize()));
            if (own.sameLine(new Ttf(Files.read(factory.regular)))) return null;
            Ttf t = new Ttf(regular);
            return t.fitted(own, own.fit(1, t));
        } catch (IOException | Ttf.Bad e) {
            return null; // the home screen keeps the factory's
        }
    }

    /** The md5 of the font last chosen. */
    synchronized String chosen() {
        String on = Files.text(new File(SET, "on"));
        return on.isEmpty() ? factory.md5 : on.split(" ")[0];
    }

    /** A job that did not go through changed nothing: the choice goes back to what the head unit has. */
    synchronized void undo() throws IOException, Root.Refused {
        Root.act("clear");
        State s = read();
        for (Item i : s.items) if (i.md5.equals(s.next)) choose(i);
    }
}
