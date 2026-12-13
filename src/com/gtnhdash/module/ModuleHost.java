package com.gtnhdash.module;

import com.gtnhdash.web.Json;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Loads dashboard modules from {@code config/gtnhdash-modules/*.jar} and reloads them when the
 * jar changes. Each jar needs {@code module.json} inside:
 * <pre>{"id":"my-module","main":"com.example.MyModule"}</pre>
 */
public final class ModuleHost {

    /** One loaded module and the class loader that owns it. */
    private static final class Loaded {

        String id;
        String name;
        File jar;
        long modified;
        DashModule module;
        URLClassLoader loader;
        String error;
        final Map<String, DashModule.RouteHandler> routes = new HashMap<String, DashModule.RouteHandler>();
    }

    private static final Map<String, Loaded> MODULES = new HashMap<String, Loaded>();
    private static File folder;
    private static boolean allowControl = true;
    private static long lastSweep;
    private static long lastTick;
    private static boolean bridgeRegistered;

    private ModuleHost() {}

    public static synchronized void start(File configDir, boolean control) {
        folder = new File(configDir, "gtnhdash-modules");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            log("module folder not writable: " + folder);
        }
        allowControl = control;
        if (!bridgeRegistered) {
            try {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new EventBridge());
                bridgeRegistered = true;
            } catch (Throwable t) {
                log("event bridge failed: " + t);
            }
        }
        sweep(true);
        log("modules folder: " + folder.getAbsolutePath());
    }

    public static synchronized void setAllowControl(boolean control) {
        allowControl = control;
        if (!bridgeRegistered) {
            try {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new EventBridge());
                bridgeRegistered = true;
            } catch (Throwable t) {
                log("event bridge failed: " + t);
            }
        }
    }

    /**
     * Picks up new / changed / removed jars. Cheap enough to call often; the mtime check keeps it
     * to a directory listing.
     */
    public static synchronized void sweep(boolean force) {
        if (folder == null) return;
        long now = System.currentTimeMillis();
        if (!force && now - lastSweep < 2000L) return;
        lastSweep = now;
        File[] jars = folder.listFiles();
        if (jars == null) return;

        // unload modules whose jar disappeared
        Iterator<Map.Entry<String, Loaded>> it = MODULES.entrySet()
            .iterator();
        while (it.hasNext()) {
            Loaded m = it.next()
                .getValue();
            if (!m.jar.isFile()) {
                unload(m);
                it.remove();
                log("module removed: " + m.id);
            }
        }

        for (File jar : jars) {
            if (!jar.isFile() || !jar.getName()
                .toLowerCase()
                .endsWith(".jar")) continue;
            String key = jar.getName();
            Loaded existing = MODULES.get(key);
            if (existing != null && existing.modified == jar.lastModified()) continue;
            if (existing != null) {
                unload(existing);
                MODULES.remove(key);
            }
            Loaded loaded = load(jar);
            if (loaded != null) MODULES.put(key, loaded);
        }
    }

    private static Loaded load(File jar) {
        Loaded m = new Loaded();
        m.jar = jar;
        m.modified = jar.lastModified();
        String entryId = null;
        String entryClass = null;
        try (JarFile jf = new JarFile(jar)) {
            JarEntry entry = jf.getJarEntry("module.json");
            if (entry == null) {
                m.error = "module.json missing";
                log("skip " + jar.getName() + ": module.json missing");
                return m;
            }
            String text;
            try (InputStream in = jf.getInputStream(entry)) {
                java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[4096];
                int n;
                while ((n = in.read(b)) > 0) buf.write(b, 0, n);
                text = new String(buf.toByteArray(), "UTF-8");
            }
            Map<String, String> meta = parseMeta(text);
            entryId = meta.get("id");
            entryClass = meta.get("main");
            String api = meta.get("api");
            if (api != null && !"1".equals(api.trim())) {
                m.error = "unsupported api version " + api;
                log("skip " + jar.getName() + ": " + m.error);
                return m;
            }
        } catch (Throwable t) {
            m.error = String.valueOf(t);
            log("read " + jar.getName() + " failed: " + t);
            return m;
        }
        if (entryId == null || entryClass == null) {
            m.error = "module.json needs id and main";
            log("skip " + jar.getName() + ": bad module.json");
            return m;
        }
        try {
            URLClassLoader loader = new URLClassLoader(new URL[] { jar.toURI()
                .toURL() }, ModuleHost.class.getClassLoader());
            Class<?> cls = Class.forName(entryClass, true, loader);
            Object instance = cls.getDeclaredConstructor()
                .newInstance();
            if (!(instance instanceof DashModule)) {
                m.error = entryClass + " does not implement DashModule";
                log(m.error);
                return m;
            }
            m.id = entryId;
            m.loader = loader;
            m.module = (DashModule) instance;
            m.name = safeName(m);
            m.module.init(new Context(m));
            log("module loaded: " + m.id + " (" + jar.getName() + ")");
            return m;
        } catch (Throwable t) {
            m.error = String.valueOf(t.getCause() == null ? t : t.getCause());
            log("load " + jar.getName() + " failed: " + m.error);
            return m;
        }
    }

    private static String safeName(Loaded m) {
        try {
            String n = m.module.name();
            return n == null || n.isEmpty() ? m.id : n;
        } catch (Throwable t) {
            return m.id;
        }
    }

    private static void unload(Loaded m) {
        try {
            if (m.module != null) m.module.dispose();
        } catch (Throwable ignored) {}
        try {
            if (m.loader != null) m.loader.close();
        } catch (Throwable ignored) {}
        m.module = null;
        m.loader = null;
        m.routes.clear();
    }

    /** Called once per second from the server tick. */
    public static synchronized void tick() {
        if (folder == null) return;
        long now = System.currentTimeMillis();
        if (now - lastTick < 1000L) return;
        lastTick = now;
        for (Loaded m : MODULES.values()) {
            if (m.module == null) continue;
            try {
                m.module.tick();
            } catch (Throwable t) {
                m.error = String.valueOf(t);
            }
        }
    }

    /** Reloads one jar by file name, or everything when the name is null. */
    public static synchronized void reload(String jarName) {
        if (jarName == null) {
            for (Loaded m : new ArrayList<Loaded>(MODULES.values())) unload(m);
            MODULES.clear();
            sweep(true);
            return;
        }
        for (Map.Entry<String, Loaded> en : new ArrayList<Map.Entry<String, Loaded>>(MODULES.entrySet())) {
            if (!en.getKey()
                .equals(jarName)) continue;
            Loaded old = en.getValue();
            unload(old);
            MODULES.remove(en.getKey());
            File jar = old.jar;
            if (jar.isFile()) {
                Loaded fresh = load(jar);
                if (fresh != null) MODULES.put(jar.getName(), fresh);
            }
            return;
        }
        sweep(true);
    }

    /** JSON list for the settings page. */
    public static synchronized Json.Obj list() {
        sweep(true);
        Json.Arr arr = Json.arr();
        for (Map.Entry<String, Loaded> en : MODULES.entrySet()) {
            Loaded m = en.getValue();
            String status = "";
            try {
                if (m.module != null) status = m.module.status();
            } catch (Throwable ignored) {}
            Json.Obj item = Json.obj()
                .put("jar", en.getKey())
                    .put("id", m.id == null ? "" : m.id)
                    .put("name", m.name == null ? "" : m.name)
                    .put("ok", m.module != null)
                    .put("error", m.error == null ? "" : m.error)
                    .put("status", status)
                .put("routes", m.routes.size())
                .put("size", m.jar.length());
            try {
                DashModule.NavPage page = m.module == null ? null : m.module.page();
                if (page != null && page.id != null) {
                    item.put("pageId", page.id)
                        .put("pageLabel", page.label == null ? m.id : page.label)
                        .put("pageIcon", page.icon == null ? "" : page.icon);
                }
            } catch (Throwable ignored) {}
            arr.add(item);
        }
        Json.Obj out = Json.obj()
            .put("folder", folder == null ? "" : folder.getAbsolutePath())
            .put("modules", arr);
        int jars = 0;
        if (folder != null) {
            File[] files = folder.listFiles();
            if (files != null) {
                for (File f : files) if (f.isFile() && f.getName()
                    .toLowerCase()
                    .endsWith(".jar")) jars++;
            }
        }
        out.put("exists", folder != null && folder.isDirectory())
            .put("readable", folder != null && folder.canRead())
            .put("jarCount", jars)
            .put("loaded", MODULES.size());
        return out;
    }

    /** Serves /api/ext/&lt;id&gt;/&lt;path&gt;; returns null when nothing matched. */
    public static synchronized String handle(String method, String path, String query) {
        return handle(method, path, query, "");
    }

    public static synchronized String handle(String method, String path, String query, String body) {
        String rest = path.substring("/api/ext/".length());
        int slash = rest.indexOf('/');
        String id = slash < 0 ? rest : rest.substring(0, slash);
        String sub = slash < 0 ? "" : rest.substring(slash + 1);
        for (Loaded m : MODULES.values()) {
            if (m.module == null || m.id == null || !m.id.equalsIgnoreCase(id)) continue;
            if ("__view".equals(sub)) {
                // optional page.html inside the jar, served as the module page body
                try (JarFile jf = new JarFile(m.jar)) {
                    JarEntry entry = jf.getJarEntry("page.html");
                    if (entry == null) return null;
                    try (InputStream in = jf.getInputStream(entry)) {
                        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
                        byte[] b = new byte[4096];
                        int n;
                        while ((n = in.read(b)) > 0) buf.write(b, 0, n);
                        return new String(buf.toByteArray(), "UTF-8");
                    }
                } catch (Throwable ignored) {
                    return null;
                }
            }
            DashModule.RouteHandler h = m.routes.get(sub);
            String tail = null;
            if (h == null) {
                for (Map.Entry<String, DashModule.RouteHandler> en : m.routes.entrySet()) {
                    String k = en.getKey();
                    if (k.endsWith("/") && sub.startsWith(k)) {
                        h = en.getValue();
                        tail = sub;
                        break;
                    }
                }
            }
            if (h == null) continue;
            try {
                return h.handle(method, tail == null ? query : (query == null ? "" : query), body);
            } catch (Throwable t) {
                return Json.obj()
                    .put("error", String.valueOf(t))
                    .toString();
            }
        }
        return null;
    }

    private static void log(String message) {
        try {
            cpw.mods.fml.common.FMLLog.info("[gtnhdash] " + message);
        } catch (Throwable ignored) {}
    }

    private static Map<String, String> parseMeta(String text) {
        Map<String, String> out = new HashMap<String, String>();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\"(\\w+)\"\\s*:\\s*\"([^\"]*)\"")
            .matcher(text);
        while (matcher.find()) out.put(matcher.group(1), matcher.group(2));
        return out;
    }

    private static final class Context implements DashModule.ModuleContext {

        private final Loaded owner;

        Context(Loaded owner) {
            this.owner = owner;
        }

        @Override
        public File dataDirectory() {
            File dir = new File(folder.getParentFile(), "gtnhdash-modules-data");
            File sub = new File(dir, owner.id);
            if (!sub.isDirectory()) sub.mkdirs();
            return sub;
        }

        @Override
        public long tickIntervalMs() {
            return 1000L;
        }

        @Override
        public boolean allowControl() {
            return allowControl;
        }

        @Override
        public void log(String message) {
            ModuleHost.log("[" + owner.id + "] " + message);
        }

        @Override
        public void route(String path, DashModule.RouteHandler handler) {
            owner.routes.put(path == null ? "" : path.replaceAll("^/+", ""), handler);
        }

        @Override
        public DashModule.Store store() {
            return new DiskStore(dataDirectory());
        }
    }

    /** Convenience for modules: builds a JSON object string. */
    public static String json(Object... keyValues) {
        Json.Obj o = Json.obj();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            o.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return o.toString();
    }

    static List<String> ids() {
        List<String> out = new ArrayList<String>();
        for (Loaded m : MODULES.values()) if (m.id != null) out.add(m.id);
        return out;
    }

    /** Simple properties-backed store; writes on save() and on every put for safety. */
    private static final class DiskStore implements DashModule.Store {

        private final java.util.Properties props = new java.util.Properties();
        private final File file;

        DiskStore(File dir) {
            this.file = new File(dir, "store.properties");
            try (java.io.InputStream in = new java.io.FileInputStream(file)) {
                props.load(in);
            } catch (Throwable ignored) {}
        }

        @Override
        public String get(String key, String def) {
            return props.getProperty(key, def);
        }

        @Override
        public void put(String key, String value) {
            if (value == null) props.remove(key);
            else props.setProperty(key, value);
            save();
        }

        @Override
        public synchronized void save() {
            try (java.io.OutputStream out = new java.io.FileOutputStream(file)) {
                props.store(out, "gtnhdash module store");
            } catch (Throwable ignored) {}
        }
    }

    /** Forwards a chat line to every module. */
    public static synchronized void dispatchChat(String player, String message) {
        for (Loaded m : MODULES.values()) {
            if (m.module == null) continue;
            try {
                m.module.onChat(player, message);
            } catch (Throwable ignored) {}
        }
    }

    /** Forwards a command to every module. */
    public static synchronized void dispatchCommand(String sender, String command) {
        for (Loaded m : MODULES.values()) {
            if (m.module == null) continue;
            try {
                m.module.onCommand(sender, command);
            } catch (Throwable ignored) {}
        }
    }
}


