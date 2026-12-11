package com.gtnhdash.data;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GregTech's shipped zh_CN lang file, loaded from the game directory.
 *
 * The server reports machine names in en_US (StatCollector uses the server locale), so the panel
 * resolves the Chinese display name itself instead of asking players to install a client pack.
 */
public final class Lang {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final Map<String, String> ZH = new HashMap<String, String>();
    /** English display name (lower-cased) -> Chinese, built from the mod's own lang files. */
    private static final Map<String, String> EN2ZH = new HashMap<String, String>();
    private static final Map<String, String> NORM2ZH = new HashMap<String, String>();
    /** translation key -> English name (used to derive texture paths). */
    private static final Map<String, String> KEY2EN = new HashMap<String, String>();
    private static final Map<String, String> BUILTIN = new HashMap<String, String>();
    static {
        BUILTIN.put("furnacearray", "\u7194\u7089\u9635\u5217");
        BUILTIN.put("steamassembler", "\u84b8\u6c7d\u7ec4\u88c5\u673a");
        BUILTIN.put("highpressuresteamassembler", "\u9ad8\u538b\u84b8\u6c7d\u7ec4\u88c5\u673a");
        BUILTIN.put("vendingmachine", "\u81ea\u52a8\u552e\u8d27\u673a");
        BUILTIN.put("largegeothermalsteamboiler", "\u5927\u578b\u5730\u70ed\u84b8\u6c7d\u9505\u7089");
        BUILTIN.put("largeboiler", "\u5927\u578b\u9505\u7089");
        BUILTIN.put("steamalloysmelter", "\u84b8\u6c7d\u5408\u91d1\u7089");
        BUILTIN.put("largesteamalloysmelter", "\u5927\u578b\u84b8\u6c7d\u5408\u91d1\u7089");
    }
    private static volatile boolean loaded;

    private Lang() {}

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        for (String name : new String[] { "GregTech_zh_CN.lang", "GregTech.lang" }) {
            File f = locate(name);
            if (f != null) load(f);
        }
        loadAssetLangs("gregtech");
        String extra = com.gtnhdash.DashMod.config() == null ? "" : com.gtnhdash.DashMod.config().langMods;
        if (extra == null || extra.trim().isEmpty()) {
            extra = "gtpp,bartworks,goodgenerator,tectech,gtnhintergalactic,twistspace,gtnhcommunitymod,gtnhextlib,sciencenotleisure,gtsr,gtsrmegaturbine,vendingmachine,gtnl,gtsteamreborn";
        }
        if (extra != null) {
            for (String mod : extra.split(",")) {
                String modId = mod.trim();
                if (!modId.isEmpty() && !"gregtech".equals(modId)) loadAssetLangs(modId);
            }
        }
    }

    /** Translate an English machine name through the mod's en_US -> zh_CN pair. */
    public static String byEnglish(String english) {
        if (english == null) return null;
        ensureLoaded();
        String exact = EN2ZH.get(english.trim()
            .toLowerCase());
        if (exact != null && !exact.isEmpty()) return exact;
        String zh = NORM2ZH.get(norm(english));
        if (zh != null && !zh.isEmpty()) return zh;
        String stripped = english.trim();
        for (String prefix : new String[] { "large ", "multi ", "high-pressure ", "high pressure ", "small ",
            "advanced " }) {
            if (stripped.toLowerCase()
                .startsWith(prefix)) {
                zh = NORM2ZH.get(norm(stripped.substring(prefix.length())));
                if (zh != null && !zh.isEmpty()) return zh;
            }
        }
        String builtin = BUILTIN.get(norm(english));
        return builtin;
    }

    /** Reads assets/&lt;mod&gt;/lang/{en_US,zh_CN}.lang straight from the mod jar on the classpath. */
    private static void loadAssetLangs(String mod) {
        Map<String, String> en = readResourceLang("/assets/" + mod + "/lang/en_US.lang");
        Map<String, String> zh = readResourceLang("/assets/" + mod + "/lang/zh_CN.lang");
        for (Map.Entry<String, String> e : en.entrySet()) {
            String value = zh.get(e.getKey());
            if (value == null) continue;
            String cleanEn = clean(e.getValue());
            String cleanZh = clean(value);
            if (cleanEn.isEmpty() || cleanZh.isEmpty()) continue;
            EN2ZH.put(cleanEn.toLowerCase(), cleanZh);
            KEY2EN.put(e.getKey(), cleanEn);
            NORM2ZH.put(norm(cleanEn), cleanZh);
            String shortEn = cleanEn.endsWith(".name") ? cleanEn.substring(0, cleanEn.length() - 5) : cleanEn;
            if (!shortEn.isEmpty()) EN2ZH.put(shortEn.toLowerCase(), cleanZh);
        }
    }

    private static Map<String, String> readResourceLang(String path) {
        Map<String, String> out = new HashMap<String, String>();
        java.io.InputStream in = Lang.class.getResourceAsStream(path);
        if (in == null) return out;
        try {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(16384);
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            for (String line : new String(buf.toByteArray(), UTF8).split("\n")) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                out.put(
                    line.substring(0, eq)
                        .trim(),
                    line.substring(eq + 1)
                        .trim());
            }
        } catch (Exception ignored) {
        } finally {
            try {
                in.close();
            } catch (Exception ignored) {}
        }
        return out;
    }

    /** English display name for a translation key, or null. */
    public static String en(String key) {
        if (key == null || key.isEmpty()) return null;
        ensureLoaded();
        String en = KEY2EN.get(key);
        return en == null || en.isEmpty() ? null : en;
    }

    private static String norm(String value) {
        return value == null ? "" : value.toLowerCase()
            .replaceAll("[^a-z0-9]", "");
    }

    private static String clean(String value) {
        if (value == null) return "";
        return value.replaceAll("§.", "")
            .replace("%s", "")
            .trim();
    }

    private static File locate(String name) {
        String[] bases = new String[] { ".", "config/..", ".." };
        for (String base : bases) {
            File f = new File(base, name);
            if (f.isFile()) return f;
        }
        return null;
    }

    private static void load(File file) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file.toPath(), UTF8);
        } catch (IOException e) {
            return;
        }
        for (String line : lines) {
            if (line == null || line.isEmpty() || line.charAt(0) == '#') continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String key = line.substring(0, eq)
                .trim();
            String value = line.substring(eq + 1)
                .trim();
            if (!key.isEmpty() && !value.isEmpty()) ZH.putIfAbsent(key, value);
        }
    }

    /** @return the Chinese name for a translation key, or null. */
    public static String zh(String key) {
        if (key == null) return null;
        ensureLoaded();
        String v = ZH.get(key);
        if (v == null) return null;
        // GT lang files use %s placeholders and § colour codes; strip both for the panel.
        v = v.replaceAll("§.", "")
            .trim();
        if (v.indexOf('%') >= 0) return null;
        return v.isEmpty() ? null : v;
    }
}
