package com.gtnhdash.data;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

/** class|meta -> Chinese name, built from assets/gtnhdash/icon-index.csv (exported when the client was Chinese). */
public final class NameIndex {

    private static final Map<String, String> NAMES = new HashMap<String, String>();
    private static boolean loaded;

    private NameIndex() {}

    private static synchronized void ensure() {
        if (loaded) return;
        loaded = true;
        InputStream in = NameIndex.class.getResourceAsStream("/assets/gtnhdash/icon-index.csv");
        if (in == null) return;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            boolean first = true;
            while ((line = r.readLine()) != null) {
                if (first) { first = false; continue; }
                String[] p = line.split(",");
                if (p.length < 4) continue;
                NAMES.put(p[1].replace("\"", "").trim() + "|" + p[2].replace("\"", "").trim(), p[3].replace("\"", ""));
            }
        } catch (Throwable ignored) {
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    /** Chinese name for a machine, or null. */
    public static String zh(String cls, long meta) {
        ensure();
        return NAMES.get(cls + "|" + meta);
    }
}