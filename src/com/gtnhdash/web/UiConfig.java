package com.gtnhdash.web;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * Per-server UI customisation: theme, accent colour and a background image.
 * Stored next to the mod config so every browser that opens the panel sees the same look.
 */
public final class UiConfig {

    private static final String[] THEMES = { "dark", "light", "midnight", "forest" };

    public String theme = "dark";
    public String accent = "#ffb02e";
    public String background = "";
    public double bgOpacity = 0.35;
    public double bgBlur = 0;
    public double bgDim = 0.55;
    /** Drawer / tab animations. */
    public boolean motion = true;

    private final File dir;
    private final File file;

    private UiConfig(File dir) {
        this.dir = dir;
        this.file = new File(dir, "gtnhdash-ui.properties");
    }

    public static UiConfig load(File dir) {
        UiConfig ui = new UiConfig(dir);
        File f = ui.file;
        if (f.isFile()) {
            Properties p = new Properties();
            InputStream in = null;
            try {
                in = new FileInputStream(f);
                p.load(in);
                ui.theme = validTheme(p.getProperty("theme", "dark"));
                ui.accent = validAccent(p.getProperty("accent", "#ffb02e"));
                ui.background = sanitizeName(p.getProperty("background", ""));
                ui.bgOpacity = clamp(parse(p.getProperty("bgOpacity"), 0.35), 0, 1);
                ui.bgBlur = clamp(parse(p.getProperty("bgBlur"), 0), 0, 30);
                ui.bgDim = clamp(parse(p.getProperty("bgDim"), 0.55), 0, 1);
                ui.motion = !"0".equals(p.getProperty("motion", "1"));
            } catch (Exception ignored) {
            } finally {
                close(in);
            }
        }
        return ui;
    }

    public synchronized void save() {
        Properties p = new Properties();
        p.setProperty("theme", theme);
        p.setProperty("accent", accent);
        p.setProperty("background", background);
        p.setProperty("bgOpacity", String.valueOf(bgOpacity));
        p.setProperty("bgBlur", String.valueOf(bgBlur));
        p.setProperty("bgDim", String.valueOf(bgDim));
        p.setProperty("motion", motion ? "1" : "0");
        OutputStream out = null;
        try {
            if (!dir.isDirectory()) dir.mkdirs();
            out = new FileOutputStream(file);
            p.store(out, "GTNH Dash UI settings");
        } catch (IOException ignored) {
        } finally {
            close(out);
        }
    }

    public synchronized Json.Obj json() {
        Json.Obj o = Json.obj();
        o.put("theme", theme);
        o.put("accent", accent);
        o.put("background", background.isEmpty() ? "" : "/api/ui/background?v=" + lastModified());
        o.put("bgOpacity", bgOpacity);
        o.put("bgBlur", bgBlur);
        o.put("bgDim", bgDim);
        o.put("motion", motion);
        return o;
    }

    /** Applies a partial update from query/form parameters. Returns true when something changed. */
    public synchronized boolean update(String theme, String accent, String background, String opacity, String blur,
        String dim, String motion) {
        boolean changed = false;
        if (theme != null) {
            String v = validTheme(theme);
            if (!v.equals(this.theme)) {
                this.theme = v;
                changed = true;
            }
        }
        if (accent != null) {
            String v = validAccent(accent);
            if (!v.equals(this.accent)) {
                this.accent = v;
                changed = true;
            }
        }
        if (background != null) {
            String v = sanitizeName(background);
            if (!v.equals(this.background)) {
                this.background = v;
                changed = true;
            }
        }
        if (opacity != null) {
            double v = clamp(parse(opacity, bgOpacity), 0, 1);
            if (v != bgOpacity) {
                bgOpacity = v;
                changed = true;
            }
        }
        if (blur != null) {
            double v = clamp(parse(blur, bgBlur), 0, 30);
            if (v != bgBlur) {
                bgBlur = v;
                changed = true;
            }
        }
        if (dim != null) {
            double v = clamp(parse(dim, bgDim), 0, 1);
            if (v != bgDim) {
                bgDim = v;
                changed = true;
            }
        }
        if (motion != null) {
            boolean v = "1".equals(motion) || "true".equalsIgnoreCase(motion);
            if (v != this.motion) {
                this.motion = v;
                changed = true;
            }
        }
        if (changed) save();
        return changed;
    }

    public File dir() {
        return dir;
    }

    public synchronized File backgroundFile() {
        if (background.isEmpty()) return null;
        File f = new File(dir, background);
        return f.isFile() ? f : null;
    }

    public synchronized void setBackgroundFile(String name) {
        if (!background.isEmpty() && !background.equals(name)) {
            File old = new File(dir, background);
            if (old.isFile()) old.delete();
        }
        background = name;
        save();
    }

    public synchronized void clearBackground() {
        if (!background.isEmpty()) {
            File old = new File(dir, background);
            if (old.isFile()) old.delete();
        }
        background = "";
        save();
    }

    private long lastModified() {
        File f = backgroundFile();
        return f == null ? 0 : f.lastModified();
    }

    private static String validTheme(String raw) {
        for (String t : THEMES) {
            if (t.equals(raw)) return t;
        }
        return "dark";
    }

    private static String validAccent(String raw) {
        if (raw == null) return "#ffb02e";
        String v = raw.trim();
        if (!v.startsWith("#")) v = "#" + v;
        if (v.matches("#[0-9a-fA-F]{6}")) return v.toLowerCase();
        return "#ffb02e";
    }

    private static String sanitizeName(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String name = new File(raw).getName();
        return name.matches("gtnhdash-bg\\.[a-z0-9]{2,5}") ? name : "";
    }

    private static double parse(String raw, double def) {
        try {
            return Double.parseDouble(raw);
        } catch (Exception e) {
            return def;
        }
    }

    private static double clamp(double v, double min, double max) {
        return v < min ? min : (v > max ? max : v);
    }

    private static void close(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (IOException ignored) {}
    }
}
