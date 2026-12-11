package com.gtnhdash.web;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Static multiblock -> texture map generated from GregTech's own bytecode
 * (BlockIcons.OVERLAY_FRONT_* field names are the iconset file names).
 *
 * Exists so dedicated servers - which have no client icon registry - can still show the real
 * machine front. Shipped as /assets/gtnhdash/icons.json.
 */
public final class IconMap {

    private static volatile Map<String, String> map;

    private IconMap() {}

    public static String pathFor(String key) {
        if (key == null || key.isEmpty()) return null;
        return map().get(key);
    }

    public static int size() {
        return map().size();
    }

    private static Map<String, String> map() {
        Map<String, String> local = map;
        if (local != null) return local;
        synchronized (IconMap.class) {
            if (map != null) return map;
            map = load();
            return map;
        }
    }

    private static Map<String, String> load() {
        Map<String, String> out = new HashMap<String, String>();
        InputStream in = IconMap.class.getResourceAsStream("/assets/gtnhdash/icons.json");
        if (in == null) return out;
        try {
            ByteArrayOutputStream buf = new ByteArrayOutputStream(8192);
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            parse(new String(buf.toByteArray(), "UTF-8"), out);
        } catch (Exception ignored) {
            // A broken map must not break icon serving.
        } finally {
            try {
                in.close();
            } catch (Exception ignored) {}
        }
        return out;
    }

    /** Just enough JSON for {"key":"value",...}. */
    private static void parse(String json, Map<String, String> out) {
        int i = 0;
        int len = json.length();
        while (i < len) {
            int k = json.indexOf('"', i);
            if (k < 0) break;
            int kEnd = endOfString(json, k + 1);
            if (kEnd < 0) break;
            String key = unescape(json.substring(k + 1, kEnd));
            int colon = json.indexOf(':', kEnd);
            if (colon < 0) break;
            int v = json.indexOf('"', colon);
            if (v < 0) break;
            int vEnd = endOfString(json, v + 1);
            if (vEnd < 0) break;
            out.put(key, unescape(json.substring(v + 1, vEnd)));
            i = vEnd + 1;
        }
    }

    private static int endOfString(String s, int from) {
        boolean escape = false;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (escape) {
                escape = false;
                continue;
            }
            if (c == '\\') escape = true;
            else if (c == '"') return i;
        }
        return -1;
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"")
            .replace("\\\\", "\\");
    }
}
