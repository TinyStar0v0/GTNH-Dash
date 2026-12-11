package com.gtnhdash.data;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Maps "class|meta" to the 1-based row number of docs/icon-filenames.csv, so drop-in files can be named 1.png, 2.png, ... */
public final class IconIndex {

    private static final Map<String, Integer> ROWS = new HashMap<String, Integer>();
    private static boolean loaded;

    private IconIndex() {}

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        InputStream in = IconIndex.class.getResourceAsStream("/assets/gtnhdash/icon-index.csv");
        if (in == null) return;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, "UTF-8"));
            String line;
            boolean first = true;
            while ((line = r.readLine()) != null) {
                if (first) {
                    first = false;
                    continue;
                }
                String[] p = line.split(",");
                if (p.length < 3) continue;
                ROWS.put(p[1] + "|" + p[2], Integer.valueOf(p[0].trim()));
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {}
        }
    }

    /** 1-based row for a machine, or -1. */
    public static int rowFor(String cls, String meta) {
        ensureLoaded();
        Integer v = ROWS.get(cls + "|" + meta);
        return v == null ? -1 : v.intValue();
    }
}