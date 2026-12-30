package com.fontpicker.app;

import android.os.FileObserver;

import java.io.File;

/** A LivePatch job of ours in NEMESIS's queue. Android tells of each change to its file; it is gone when the job is done. */
final class Job extends FileObserver {
    interface End {
        /** why: null when it went well. Called once, on any thread. */
        void ended(String why);
    }

    private static final String QUEUE = "/data/nemesis/queue";
    private final String seq;
    private final End end;
    private boolean over;

    Job(String seq, End end) {
        super(QUEUE, MOVED_TO | CLOSE_WRITE | DELETE);
        this.seq = seq;
        this.end = end;
    }

    /** Its number, "" for none. */
    static String find() {
        File[] all = new File(QUEUE).listFiles();
        if (all != null) for (File f : all) {
            if (!f.getName().endsWith(".job")) continue;
            String t = "\n" + Files.text(f) + "\n";
            // (an interrupted one waits for the owner, in the Manager)
            if (t.contains("\naction=repair\n") && t.contains("\nid=font-picker\n") && !t.contains("\nstate=interrupted\n")) return f.getName().replace(".job", "");
        }
        return "";
    }

    void watch() {
        startWatching();
        look(); // it may have ended before
    }

    @Override
    public void onEvent(int event, String path) {
        if (path != null && path.equals(seq + ".job")) look();
    }

    private synchronized void look() {
        if (over) return;
        String why = null;
        if (new File(QUEUE, seq + ".job").exists()) {
            String t = "\n" + Files.text(new File(QUEUE, seq + ".job")) + "\n";
            if (!t.contains("\nstate=failed\n") && !t.contains("\nstate=interrupted\n")) return;
            String out = Files.text(new File(QUEUE, seq + ".out"));
            why = out.substring(out.lastIndexOf('\n') + 1);
        }
        over = true;
        stopWatching();
        end.ended(why);
    }
}
