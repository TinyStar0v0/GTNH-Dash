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
        BUILTIN.put("coal", "\u7164\u70ad");
        BUILTIN.put("charcoal", "\u6728\u70ad");
        BUILTIN.put("iron ingot", "\u94c1\u952d");
        BUILTIN.put("gold ingot", "\u91d1\u952d");
        BUILTIN.put("diamond", "\u94bb\u77f3");
        BUILTIN.put("redstone", "\u7ea2\u77f3");
        BUILTIN.put("lapis lazuli", "\u9752\u91d1\u77f3");
        BUILTIN.put("emerald", "\u7eff\u5b9d\u77f3");
        BUILTIN.put("quartz", "\u77f3\u82f1");
        BUILTIN.put("glass", "\u73bb\u7483");
        BUILTIN.put("sand", "\u6c99\u5b50");
        BUILTIN.put("gravel", "\u783e\u77f3");
        BUILTIN.put("clay", "\u9ecf\u571f");
        BUILTIN.put("flint", "\u71e7\u77f3");
        BUILTIN.put("obsidian", "\u9ed1\u66dc\u77f3");
        BUILTIN.put("gunpowder", "\u706b\u836f");
        BUILTIN.put("stick", "\u6728\u68cd");
        BUILTIN.put("string", "\u7ebf");
        BUILTIN.put("feather", "\u7fbd\u6bdb");
        BUILTIN.put("leather", "\u76ae\u9769");
        BUILTIN.put("paper", "\u7eb8");
        BUILTIN.put("book", "\u4e66");
        BUILTIN.put("sugar", "\u7cd6");
        BUILTIN.put("wheat", "\u5c0f\u9ea6");
        BUILTIN.put("egg", "\u86cb");
        BUILTIN.put("water", "\u6c34");
        BUILTIN.put("lava", "\u5ca9\u6d46");
        BUILTIN.put("steam", "\u84b8\u6c7d");
        BUILTIN.put("creosote oil", "\u6742\u915a\u6cb9");
        BUILTIN.put("ironingot", "\u94c1\u952d");
        BUILTIN.put("ironplate", "\u94c1\u677f");
        BUILTIN.put("ironnugget", "\u94c1\u7c92");
        BUILTIN.put("goldingot", "\u91d1\u952d");
        BUILTIN.put("copperingot", "\u94dc\u952d");
        BUILTIN.put("tiningot", "\u9521\u952d");
        BUILTIN.put("bronzeingot", "\u9752\u94dc\u952d");
        BUILTIN.put("steelingot", "\u94a2\u952d");
        BUILTIN.put("lead ingot", "\u94c5\u952d");
        BUILTIN.put("silveringot", "\u94f6\u952d");
        BUILTIN.put("nickelingot", "\u954d\u952d");
        BUILTIN.put("zincingot", "\u950c\u952d");
        BUILTIN.put("aluminiumingot", "\u94dd\u952d");
        BUILTIN.put("aluminumingot", "\u94dd\u952d");
        BUILTIN.put("titaniumingot", "\u949b\u952d");
        BUILTIN.put("tungsteningot", "\u94a8\u952d");
        BUILTIN.put("platinum ingot", "\u94c2\u952d");
        BUILTIN.put("uraniumingot", "\u94c0\u952d");
        BUILTIN.put("darkashes", "\u6697\u7070");
        BUILTIN.put("ashes", "\u7070\u70ec");
        BUILTIN.put("irondust", "\u94c1\u7c89");
        BUILTIN.put("golddust", "\u91d1\u7c89");
        BUILTIN.put("copperdust", "\u94dc\u7c89");
        BUILTIN.put("tindust", "\u9521\u7c89");
        BUILTIN.put("coaldust", "\u7164\u7c89");
        BUILTIN.put("charcoaldust", "\u6728\u70ad\u7c89");
        BUILTIN.put("smallpiledust", "\u5c0f\u5806\u7c89");
        BUILTIN.put("tinypledust", "\u5c0f\u64ae\u7c89");
        BUILTIN.put("tinydustpile", "\u5c0f\u64ae\u7c89");
        BUILTIN.put("craftingtable", "\u5de5\u4f5c\u53f0");
        BUILTIN.put("chest", "\u7bb1\u5b50");
        BUILTIN.put("torch", "\u706b\u628a");
        BUILTIN.put("ladder", "\u68af\u5b50");
        BUILTIN.put("clayball", "\u9ecf\u571f\u7403");
        BUILTIN.put("brick", "\u7816");
        BUILTIN.put("stonepickaxe", "\u77f3\u9550");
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
        // every installed mod's own en_US/zh_CN pair (vanilla, AE2, addons, everything)
        try {
            for (cpw.mods.fml.common.ModContainer mc : cpw.mods.fml.common.Loader.instance()
                .getActiveModList()) {
                String id = mc.getModId();
                if (id == null || id.isEmpty() || "gregtech".equals(id)) continue;
                try {
                    loadAssetLangs(id);
                } catch (Throwable ignored) {}
            }
            loadAssetLangs("minecraft");
        } catch (Throwable ignored) {}
        loadBundledZh();
        loadExtraLangDir();
    }

    /** Full community translation shipped inside the jar (GT config-lang format: "  S:key=value"). */
    private static void loadBundledZh() {
        loadBundledOne("/assets/gtnhdash/lang/GregTech_zh_CN.lang");
        loadBundledOne("/assets/gtnhdash/lang/pack-zh.lang");
        loadEnZh("/assets/gtnhdash/lang/en-zh.lang");
    }

    private static void loadBundledOne(String resource) {
        java.io.InputStream in = Lang.class.getResourceAsStream(resource);
        if (in == null) return;
        try {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(65536);
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            for (String raw : new String(buf.toByteArray(), UTF8).split("\n")) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int colon = line.indexOf(':');
                if (colon > 0 && colon < 3) line = line.substring(colon + 1).trim();
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String key = line.substring(0, eq).trim();
                String value = clean(line.substring(eq + 1).trim());
                if (key.isEmpty() || value.isEmpty()) continue;
                ZH.put(key, value);
                String en = KEY2EN.get(key);
                if (en != null && !en.isEmpty()) {
                    EN2ZH.put(en.toLowerCase(), value);
                    NORM2ZH.put(norm(en), value);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    /** Extra zh_CN.lang files dropped into config/gtnhdash-lang (e.g. from a translation resource pack). */
    private static void loadExtraLangDir() {
        try {
            File dir = new File(com.gtnhdash.DashMod.config().file().getParentFile(), "gtnhdash-lang");
            File[] files = dir.listFiles();
            if (files == null) return;
            for (File f : files) {
                if (f.isFile() && f.getName().toLowerCase().endsWith(".lang")) loadExtra(f);
            }
        } catch (Throwable ignored) {}
    }

    private static void loadExtra(File file) {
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
            String key = line.substring(0, eq).trim();
            String value = clean(line.substring(eq + 1).trim());
            if (key.isEmpty() || value.isEmpty()) continue;
            ZH.put(key, value);
            String en = KEY2EN.get(key);
            if (en != null && !en.isEmpty()) {
                EN2ZH.put(en.toLowerCase(), value);
                NORM2ZH.put(norm(en), value);
            }
        }
    }

    /** Translate an English machine name through the mod's en_US -> zh_CN pair. */
    public static String byEnglish(String english) {
        if (english == null) return null;
        ensureLoaded();
        String probe = norm(english);
        if (probe.isEmpty()) return null;   // CJK-only names normalise to "" and would match junk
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
        if (builtin == null) builtin = BUILTIN.get(english.trim().toLowerCase());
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

    /** Chinese display name for an item or fluid, or the original English when unknown. */
    public static String display(String english) {
        if (english == null || english.isEmpty()) return english;
        if (hasCjk(english)) return english;   // already localised by the server
        String zh = byEnglish(english);
        if (zh != null && !zh.isEmpty()) return zh;
        int p = english.indexOf(" (");
        if (p > 0) {
            zh = byEnglish(english.substring(0, p));
            if (zh != null && !zh.isEmpty()) return zh;
        }
        return english;
    }

    public static int sizeEn2Zh() {
        ensureLoaded();
        return EN2ZH.size();
    }

    public static int sizeKey2En() {
        ensureLoaded();
        return KEY2EN.size();
    }

    public static int sizeZh() {
        ensureLoaded();
        return ZH.size();
    }

    /** Direct English-name -> Chinese pairs (generated from all installed mods). */
    private static void loadEnZh(String resource) {
        java.io.InputStream in = Lang.class.getResourceAsStream(resource);
        if (in == null) return;
        try {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(1 << 20);
            byte[] chunk = new byte[16384];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            for (String line : new String(buf.toByteArray(), UTF8).split("\n")) {
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String en = line.substring(0, eq).trim();
                String zh = line.substring(eq + 1).trim();
                if (en.isEmpty() || zh.isEmpty()) continue;
                EN2ZH.put(en.toLowerCase(), zh);
                NORM2ZH.put(norm(en), zh);
            }
        } catch (Throwable ignored) {
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    private static boolean hasCjk(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) return true;
        }
        return false;
    }
}


