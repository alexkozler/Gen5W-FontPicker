package com.fontpicker.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Commands as root, through NEMESIS's channel. Not on the main thread. */
final class Root {
    private static final String NEMESIS = "/system/xbin/nemesis";
    /** Where the package is. */
    static final String PACKAGE = "/data/nemesis/apps/font-picker/";

    private Root() {}

    /** The command said no; the message is its last line. */
    static final class Refused extends Exception {
        Refused(String s) {
            super(s);
        }
    }

    static void restart() throws IOException, Refused {
        run(NEMESIS + " reboot");
    }

    static String act(String what) throws IOException, Refused {
        return run("sh " + PACKAGE + "bin/act.sh " + what);
    }

    /** Its last line. */
    private static String run(String command) throws IOException, Refused {
        Process p = new ProcessBuilder(NEMESIS, "root", "-c", command).redirectErrorStream(true).start();
        try {
            p.getOutputStream().close();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String last = "";
            for (String l; (l = r.readLine()) != null; ) if (!l.trim().isEmpty()) last = l.trim();
            if (p.waitFor() != 0) throw new Refused(last);
            return last;
        } catch (InterruptedException e) {
            throw new IOException(e);
        } finally {
            p.destroy();
        }
    }
}
