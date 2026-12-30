package com.fontpicker.app;

import android.graphics.Typeface;
import android.util.LruCache;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Each font's name in the font itself, for the list: a few letters of it, kept in memory. Its threads take what is wanted
 * most, one after the other, until all of it is there. So a list that moves on changes what comes next, and loses nothing.
 */
final class Names {
    /** On the main thread. */
    interface Got {
        /** t: null when it cannot be had now. */
        void name(Font f, Typeface t);

        /** Google does not have these (any more). */
        void gone(List<Font> fonts);
    }

    private static final File DIR = new File(Mine.MEMORY, "names");
    /** Android keeps five connections open: these to the font files' server, and one to the other. */
    static final int THREADS = 4;

    /** The ones in view and around them (never more than 27 are wanted): what the list has left behind goes, file and all. */
    private static final int KEPT = 40;
    /** A file on a USB drive is copied to memory, and one larger than this is not worth it for its name. */
    private static final int BIG = 4 << 20;

    private final LruCache<String, Typeface> ready = new LruCache<String, Typeface>(KEPT) {
        @Override
        protected void entryRemoved(boolean evicted, String id, Typeface old, Typeface now) {
            if (evicted && !busy.contains(id)) new File(DIR, id + ".ttf").delete();
        }
    };
    private final Map<String, String> urls = new HashMap<>();
    private final Set<String> busy = new HashSet<>(), failed = new HashSet<>();
    private List<Font> wanted = Collections.emptyList();
    private int working;
    /** Counts the times they were wanted again: what fails after that but was begun before it is tried once more. */
    private int again;
    /** While the first question is out, the other threads get their connections ready. */
    private boolean asking;
    private int greetings = THREADS - 1;
    /** The folder is there. */
    private boolean open;
    private final Got got;

    Names(Got got) {
        this.got = got;
    }

    /** bin/act.sh has made the folder: files can be put there. */
    synchronized void open() {
        if (open) return;
        Files.trim(DIR, KEPT); // (those of the last time)
        open = true;
        start();
    }

    /** Null when it is not there (yet). */
    Typeface get(Font f) {
        return ready.get(f.id);
    }

    /** Tried, and not to be had until it is wanted again. */
    synchronized boolean failed(Font f) {
        return failed.contains(f.id);
    }

    /** The fonts to have now, the ones needed most first. again: also those that could not be had before. */
    synchronized void want(List<Font> fonts, boolean again) {
        wanted = fonts;
        if (again) {
            this.again++;
            failed.clear();
        }
        start();
    }

    private void start() {
        int n = 0;
        for (Font f : wanted) if (missing(f)) n++;
        for (; n > 0 && working < THREADS; n--, working++) Work.NAMES.execute(this::work);
    }

    private boolean missing(Font f) {
        return ready.get(f.id) == null && !busy.contains(f.id) && !failed.contains(f.id);
    }

    private void work() {
        for (Runnable r; (r = next()) != null; ) r.run();
    }

    /** One font whose file is here or whose address is known, or the question for the addresses of all the others. */
    private synchronized Runnable next() {
        List<Font> ask = new ArrayList<>();
        int begun = again;
        for (Font f : wanted) {
            if (!missing(f)) continue;
            if (!urls.containsKey(f.id) && !here(f).exists() && f.isGoogles()) ask.add(f);
            else if (open && ask.isEmpty()) {
                busy.add(f.id);
                return () -> load(f, begun);
            }
        }
        for (Font f : ask) busy.add(f.id);
        if (!ask.isEmpty()) {
            asking = true;
            return () -> ask(ask, begun);
        }
        if (asking && greetings > 0) {
            greetings--;
            return Net::greet;
        }
        working--;
        return null;
    }

    private void ask(List<Font> fonts, int begun) {
        List<Font> gone = new ArrayList<>();
        Map<String, String> faces = null;
        try {
            faces = Net.faces(Font.namesUrl(fonts));
            // one that is always there: without it the answer says nothing about the others
            if (!faces.containsKey(Font.KNOWN)) faces = null;
        } catch (IOException e) {
            // the names stay in the head unit's own font
        }
        synchronized (this) {
            asking = false;
            for (Font f : fonts) {
                busy.remove(f.id);
                String url = faces == null ? null : faces.get(f.family + " " + f.regular);
                if (url != null) urls.put(f.id, url);
                else if (begun == again) failed.add(f.id);
                if (url == null && faces != null) gone.add(f);
            }
            start(); // the other threads can go on with these
        }
        if (faces == null) Work.main(() -> {
            for (Font f : fonts) got.name(f, null);
        });
        else if (!gone.isEmpty()) Work.main(() -> got.gone(gone));
    }

    private void load(Font f, int begun) {
        Typeface t = null;
        File from = here(f);
        try {
            if (!from.exists() && f.isGoogles()) Files.write(from, Net.get(url(f), 1 << 20));
            else if (!from.exists() && f.file != null && f.file.length() <= BIG) Files.write(from, Files.read(f.file));
            t = from.exists() ? Typeface.createFromFile(from) : Typeface.DEFAULT;
        } catch (IOException e) {
            // as above
        } catch (RuntimeException e) {
            file(f).delete(); // damaged
        }
        Typeface it = t;
        synchronized (this) {
            busy.remove(f.id);
            urls.remove(f.id);
            if (it != null) ready.put(f.id, it);
            else if (begun == again) failed.add(f.id);
        }
        Work.main(() -> got.name(f, it));
    }

    private synchronized String url(Font f) {
        return urls.get(f.id);
    }

    private File file(Font f) {
        return new File(DIR, f.id + ".ttf");
    }

    /** The whole font when it is on the unit, else the letters of its name. */
    private File here(Font f) {
        if (f.id.isEmpty()) return Mine.STOCK;
        File whole = new File(Mine.FONTS, f.id + "/Regular.ttf");
        return whole.exists() ? whole : file(f);
    }
}
