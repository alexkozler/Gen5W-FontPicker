package com.fontpicker.app;

import android.content.Context;
import android.util.JsonReader;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** The fonts there are: Fontsource's list of Google's, kept on the unit and read again once a week, when the app is opened. */
final class Catalog {
    private static final long WEEK = 7 * 24 * 3600 * 1000L;

    private Catalog() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), "catalog");
    }

    /** Empty when it was never read. */
    static List<Font> kept(Context c) {
        List<Font> r = new ArrayList<>();
        String all = Files.text(file(c));
        if (!all.isEmpty()) for (String l : all.split("\n")) r.add(new Font(l));
        return r;
    }

    static boolean old(Context c) {
        // (either way: the unit's clock can be years off until it knows the time)
        return Math.abs(System.currentTimeMillis() - file(c).lastModified()) > WEEK;
    }

    static List<Font> fetch(Context c) throws IOException {
        List<Font> r = new ArrayList<>();
        StringBuilder all = new StringBuilder();
        try (JsonReader j = new JsonReader(new InputStreamReader(new ByteArrayInputStream(Net.get(Net.LIST, 8 << 20)), "UTF-8"))) {
            j.beginArray();
            while (j.hasNext()) {
                String l = font(j);
                if (l == null) continue;
                r.add(new Font(l));
                all.append(l).append('\n');
            }
        } catch (IllegalStateException | NumberFormatException e) {
            throw new Net.BadReply("list");
        }
        if (r.isEmpty()) throw new Net.BadReply("empty list");
        Files.write(file(c), all.toString().getBytes("UTF-8"));
        return r;
    }

    /** Null for one that is not Google's (its files are elsewhere) or only there in italics. */
    private static String font(JsonReader j) throws IOException {
        String id = "", family = "", category = "", license = "", type = "";
        List<String> weights = new ArrayList<>(), subsets = new ArrayList<>(), styles = new ArrayList<>();
        j.beginObject();
        while (j.hasNext()) {
            switch (j.nextName()) {
            case "id": id = j.nextString(); break;
            case "family": family = j.nextString(); break;
            case "category": category = j.nextString(); break;
            case "license": license = j.nextString(); break;
            case "type": type = j.nextString(); break;
            case "weights": strings(j, weights); break;
            case "subsets": strings(j, subsets); break;
            case "styles": strings(j, styles); break;
            default: j.skipValue();
            }
        }
        j.endObject();
        // (the id becomes a folder's name)
        return type.equals("google") && id.matches("[a-z0-9-]+") && !weights.isEmpty() && styles.contains("normal")
                ? Font.line(id, family, category, license, weights, subsets) : null;
    }

    private static void strings(JsonReader j, List<String> to) throws IOException {
        j.beginArray();
        while (j.hasNext()) to.add(j.nextString());
        j.endArray();
    }
}
