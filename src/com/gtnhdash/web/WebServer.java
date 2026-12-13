package com.gtnhdash.web;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

import net.minecraft.item.ItemStack;

import com.gtnhdash.DashConfig;
import com.gtnhdash.DashMod;
import com.gtnhdash.data.DashboardState;
import com.sun.net.httpserver.Headers;import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

/**
 * Embedded read/write HTTP API + static single-page UI.
 *
 * Security posture: loopback bind by default, bearer token on every /api route, no CORS,
 * strict CSP, 64 KiB request cap, 8 concurrent requests, 5 s handler deadline.
 */
public final class WebServer {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int MAX_BODY = 64 * 1024;
    private static final Pattern MACHINE_ID = Pattern.compile("(-?\\d+):(-?\\d+):(-?\\d+):(-?\\d+)");

    private final DashConfig cfg;
    private final UiConfig ui;
    private final DashboardState state;
    private final Map<String, Asset> assets = new HashMap<String, Asset>();
    private final Semaphore concurrent = new Semaphore(8);

    private HttpServer server;
    private ExecutorService executor;
    private volatile byte[] cachedPayload;
    private volatile String cachedEtag = "";
    private final Auth auth;
    private static final byte[] NO_ICON = new byte[0];
    private final java.util.concurrent.ConcurrentHashMap<String, byte[]> iconCache = new java.util.concurrent.ConcurrentHashMap<String, byte[]>();

    public WebServer(DashConfig cfg, DashboardState state) {
        this.cfg = cfg;
        this.state = state;
        this.auth = new Auth(cfg);
        this.ui = UiConfig.load(cfg.file().getParentFile());
        assets.put("/", asset("index.html", "text/html; charset=utf-8"));
        assets.put("/index.html", asset("index.html", "text/html; charset=utf-8"));
        assets.put("/app.js", asset("app.js", "application/javascript; charset=utf-8"));
        assets.put("/style.css", asset("style.css", "text/css; charset=utf-8"));
        assets.put("/sound/interrupt.ogg", asset("sound/interrupt.ogg", "audio/ogg"));
        assets.put("/logo.png", asset("logo.png", "image/png"));
    }

    private volatile int actualPort;
    private volatile byte[] exportCache;
    private volatile long exportCacheAt;

    public boolean isRunning() {
        return server != null;
    }

    /** Port actually bound; differs from {@code web.port} when the fallback kicked in. */
    public int actualPort() {
        return actualPort == 0 ? cfg.port : actualPort;
    }

    public void start() throws IOException {
        if (!cfg.enabled) return;
        System.setProperty("sun.net.httpserver.maxReqTime", "60");
        // Icon export builds ~100 PNGs on the server thread; JDK aborts responses after this many seconds.
        System.setProperty("sun.net.httpserver.maxRspTime", "180");
        System.setProperty("sun.net.httpserver.idleInterval", "10");
        System.setProperty("sun.net.httpserver.maxIdleConnections", "16");

        InetAddress addr = InetAddress.getByName(cfg.bindAddress);
        IOException last = null;
        int attempts = cfg.portAutoFallback ? 12 : 1;
        for (int i = 0; i < attempts; i++) {
            int port = cfg.port + i;
            if (port > 65535) break;
            try {
                server = HttpServer.create(new InetSocketAddress(addr, port), 32);
                actualPort = port;
                break;
            } catch (IOException e) {
                last = e; // port busy: try the next one so the panel still comes up
            }
        }
        if (server == null) {
            if (last != null) throw last;
            throw new IOException("no free port near " + cfg.port);
        }
        if (actualPort != cfg.port) {
            com.gtnhdash.DashMod.LOG.warn(
                "web.port {} was busy, dashboard moved to {} (set web.port explicitly to pin it)",
                Integer.valueOf(cfg.port),
                Integer.valueOf(actualPort));
        }
        executor = Executors.newFixedThreadPool(4, new ThreadFactory() {

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "gtnhdash-web");
                t.setDaemon(true);
                return t;
            }
        });
        server.setExecutor(executor);
        server.createContext("/", new Handler());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private final class Handler implements HttpHandler {

        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!concurrent.tryAcquire()) {
                send(ex, 429, "text/plain; charset=utf-8", "busy".getBytes(UTF8), false);
                return;
            }
            try {
                dispatch(ex);
            } catch (Throwable t) {
                DashMod.LOG.warn("dashboard request failed", t);
                try {
                    send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"internal\"}".getBytes(UTF8), false);
                } catch (IOException ignored) {}
            } finally {
                concurrent.release();
                ex.close();
            }
        }
    }

    private void dispatch(HttpExchange ex) throws IOException {
        secureHeaders(ex.getResponseHeaders());
        String path = ex.getRequestURI()
            .getPath();
        String method = ex.getRequestMethod();

        if (!"GET".equals(method) && !"HEAD".equals(method) && !"POST".equals(method)) {
            ex.getResponseHeaders()
                .set("Allow", "GET, HEAD, POST");
            send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
            return;
        }

        if (path.startsWith("/api/")) {
            api(ex, path, method);
            return;
        }

        // One-click login: exchange ?token= for an HttpOnly cookie and strip it from the address bar.
        if (("GET".equals(method) || "HEAD".equals(method)) && ("/".equals(path) || "/index.html".equals(path))
            && auth.queryTokenValid(ex)) {
            ex.getResponseHeaders()
                .set("Set-Cookie", auth.newSessionCookie());
            ex.getResponseHeaders()
                .set("Location", "/");
            ex.sendResponseHeaders(303, -1);
            return;
        }

        Asset asset = assets.get(path);
        if (asset == null) {
            send(ex, 404, "text/plain; charset=utf-8", "not found".getBytes(UTF8), false);
            return;
        }
        ex.getResponseHeaders()
            .set("Cache-Control", "no-cache");
        send(ex, 200, asset.type, asset.body, false);
    }

    private void api(HttpExchange ex, String path, String method) throws IOException {
        if (moduleApi(ex, path)) return;
        if ("/api/login".equals(path)) {
            login(ex, method);
            return;
        }
        if ("/api/session".equals(path)) {
            session(ex);
            return;
        }
        if ("/api/logout".equals(path)) {
            logout(ex, method);
            return;
        }

        Auth.Result who = auth.check(ex);
        if (!who.ok) {
            ex.getResponseHeaders()
                .set("WWW-Authenticate", "Bearer realm=\"gtnhdash\"");
            send(ex, 401, "application/json; charset=utf-8", "{\"error\":\"unauthorized\"}".getBytes(UTF8), false);
            return;
        }
        // Cookie auth needs a custom header on writes so a cross-site form cannot trigger control.
        if ("POST".equals(method) && "cookie".equals(who.via) && !Auth.csrfOk(ex)) {
            send(ex, 403, "application/json; charset=utf-8", "{\"error\":\"csrf\"}".getBytes(UTF8), false);
            return;
        }

        if ("/api/ui".equals(path)) {
            uiEndpoint(ex, method);
            return;
        }
        if ("/api/ui/background".equals(path)) {
            uiBackground(ex, method);
            return;
        }
        if ("/api/machines/meta".equals(path)) {
            if ("POST".equals(method)) {
                java.util.Map<String, String> form = parseForm(readBody(ex));
                state.machineMeta().set(form.get("id"), form.get("group"), form.get("note"));
            }
            sendJson(ex, Json.bytes(state.machineMeta().json()));
            return;
        }
        if ("/api/catalog".equals(path)) {
            catalog(ex);
            return;
        }
        if ("/api/alerts".equals(path)) {
            if ("POST".equals(method)) state.clearAlerts();
            Json.Obj o = Json.obj();
            o.put("alerts", state.alertsJson());
            o.put("seq", state.alertSeqValue());
            sendJson(ex, Json.bytes(o));
            return;
        }
        if ("/api/machine".equals(path)) {
            final String id = stringParam(ex, "id");
            Json.Obj detail = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() throws Exception {
                    return com.gtnhdash.data.MachineDetails.describe(com.gtnhdash.mc.Mc.server(), id);
                }
            }, 4000L);
            sendJson(ex, Json.bytes(detail == null ? Json.obj().put("error", "timeout") : detail));
            return;
        }
        if ("/api/selfcheck".equals(path)) {
            Json.Obj o = Json.obj();
            o.put("build", com.gtnhdash.DashMod.BUILD);
            o.put("langEn2Zh", com.gtnhdash.data.Lang.sizeEn2Zh());
            o.put("langKey2En", com.gtnhdash.data.Lang.sizeKey2En());
            o.put("langZh", com.gtnhdash.data.Lang.sizeZh());
            Json.Obj probe = Json.obj();
            for (String s : new String[] { "Iron Ingot", "Steam", "Molten Steel", "Steam Compressor",
                "Furnace Array", "GregTech Machine" }) {
                String v = com.gtnhdash.data.Lang.display(s);
                probe.put(s, v == null ? "" : v);
            }
            o.put("display", probe);
            o.put("machines", state.machineCount());
            sendJson(ex, Json.bytes(o));
            return;
        }
        if (path.startsWith("/api/ae/")) {
            ae(ex, path, method);
            return;
        }
        if ("/api/health".equals(path)) {
            Json.Obj o = Json.obj();
            o.put("ok", true);
            o.put("ticks", state.ticks());
            o.put("payloadBytes", state.payload().length);
            o.put("generatedAt", state.generatedAt());
            o.put("machines", state.machineCount());
            sendJson(ex, Json.bytes(o));
            return;
        }

        if ("/api/state".equals(path)) {
            if (!"GET".equals(method) && !"HEAD".equals(method)) {
                send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
                return;
            }
            state.ensureBooted();
            byte[] body = state.payload();
            if (body != cachedPayload) {
                cachedPayload = body;
                cachedEtag = "\"" + md5(body) + "\"";
            }
            String inm = ex.getRequestHeaders()
                .getFirst("If-None-Match");
            if (cachedEtag.equals(inm)) {
                ex.getResponseHeaders()
                    .set("ETag", cachedEtag);
                ex.sendResponseHeaders(304, -1);
                return;
            }
            sendJson(ex, body, cachedEtag);
            return;
        }


        if ("/api/icon".equals(path)) {
            icon(ex);
            return;
        }

        if ("/api/alerts/test".equals(path)) {
            if (!"POST".equals(method)) {
                send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
                return;
            }
            sendJson(ex, Json.bytes(state.injectTestAlert()));
            return;
        }

        if ("/api/net".equals(path)) {
            Json.Obj o = Json.obj();
            o.put("bind", cfg.bindAddress);
            o.put("port", actualPort());
            o.put("remote", Auth.remote(ex));
            o.put("loopbackOnly", "127.0.0.1".equals(cfg.bindAddress) || "::1".equals(cfg.bindAddress));
            sendJson(ex, Json.bytes(o));
            return;
        }

        if ("/api/tiers".equals(path)) {
            byte[] tiers = readResource("/assets/gtnhdash/tiers.json");
            send(ex, 200, "application/json; charset=utf-8", tiers == null ? "{}".getBytes(UTF8) : tiers, false);
            return;
        }
        if ("/api/mux/status".equals(path)) {
            Json.Obj o = Json.obj();
            com.gtnhdash.mux.PortMux mux = DashMod.mux();
            o.put("enabled", cfg.muxEnabled);
            o.put("running", mux != null && mux.isRunning());
            o.put("listenPort", cfg.muxListenPort);
            o.put("backendPort", cfg.muxBackendPort);
            o.put("httpPort", actualPort());
            if (mux != null) {
                o.put("connections", mux.connections());
                o.put("http", mux.httpConnections());
                o.put("minecraft", mux.mcConnections());
                o.put("errors", mux.errors());
                if (!mux.lastError().isEmpty()) o.put("lastError", mux.lastError());
            } else if (cfg.muxEnabled) {
                o.put("lastError", DashMod.muxError());
            }
            sendJson(ex, Json.bytes(o));
            return;
        }

        if ("/api/network".equals(path)) {
            int window = intParam(ex, "window", 0, 0, 7);
            Json.Obj o = state.networkFor(window);
            sendJson(ex, Json.bytes(o));
            return;
        }

        if ("/api/network/activate".equals(path)) {
            boolean ok = state.activateNetwork();
            sendJson(ex, Json.bytes(Json.obj().put("ok", ok)));
            return;
        }

        if ("/api/machines/control".equals(path)) {
            if (!"POST".equals(method)) {
                send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
                return;
            }
            String body = readBody(ex);
            if (body == null) {
                send(ex, 413, "application/json; charset=utf-8", "{\"error\":\"body-too-large\"}".getBytes(UTF8), false);
                return;
            }
            boolean start = body.contains("\"start\"");
            List<String> ids = new ArrayList<String>();
            Matcher m = MACHINE_ID.matcher(body);
            while (m.find() && ids.size() < 512) ids.add(m.group());
            if (ids.isEmpty()) {
                send(ex, 400, "application/json; charset=utf-8", "{\"error\":\"no-ids\"}".getBytes(UTF8), false);
                return;
            }
            Json.Obj result = state.control(ids, start);
            sendJson(ex, Json.bytes(result));
            return;
        }

        if (path.startsWith("/api/players/")) {
            String rest = path.substring("/api/players/".length());
            if (rest.endsWith("/inventory")) {
                String uuid = rest.substring(0, rest.length() - "/inventory".length());
                sendJson(ex, Json.bytes(state.playerInventory(uuid)));
                return;
            }
        }

        if ("/api/modules".equals(path) || "/api/modules/reload".equals(path)) {
            boolean reload = "/api/modules/reload".equals(path);
            if (reload && !cfg.allowControl) {
                sendJson(ex, Json.bytes(Json.obj().put("error", "control-disabled")));
                return;
            }
            if (reload) com.gtnhdash.module.ModuleHost.reload(stringParam(ex, "jar"));
            else com.gtnhdash.module.ModuleHost.sweep(true);
            Json.Obj r = com.gtnhdash.module.ModuleHost.list();
            sendJson(ex, Json.bytes(r));
            return;
        }
        if (path.startsWith("/api/ext/")) {
            String reqBody = "";
            try {
                reqBody = readBody(ex);
            } catch (Throwable ignored) {}
            String body = com.gtnhdash.module.ModuleHost.handle(ex.getRequestMethod(), path, ex.getRequestURI().getQuery(), reqBody);
            if (body != null) {
                sendJson(ex, body.getBytes("UTF-8"));
                return;
            }
        }
        send(ex, 404, "application/json; charset=utf-8", "{\"error\":\"unknown-route\"}".getBytes(UTF8), false);
    }

    // ------------------------------------------------------------------ helpers

    /** Serves real sprites: GT per-meta items, vanilla items/blocks, and client-resolved icons. */
    /**
     * One-off export: every registered GT machine's real icon, zipped, so the panel can bundle them
     * for dedicated servers (where the client icon registry does not exist).
     */
    private void exportIcons(HttpExchange ex) throws IOException {
        byte[] zip = exportCache;
        if (zip == null || System.currentTimeMillis() - exportCacheAt > 120000L) {
            zip = state.call(new java.util.concurrent.Callable<byte[]>() {

                @Override
                public byte[] call() {
                    return buildIconZip();
                }
            }, 180000L);
            if (zip == null) {
                send(ex, 503, "application/json; charset=utf-8", "{\"error\":\"export-timeout\"}".getBytes(UTF8), false);
                return;
            }
            exportCache = zip;
            exportCacheAt = System.currentTimeMillis();
        }
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "application/zip");
        h.set("Content-Disposition", "attachment; filename=\"gtnhdash-icons.zip\"");
        h.set("Content-Length", Integer.toString(zip.length));
        ex.sendResponseHeaders(200, zip.length);
        if (!"HEAD".equals(ex.getRequestMethod())) {
            OutputStream os = ex.getResponseBody();
            os.write(zip);
            os.flush();
        }
    }

    private static byte[] buildIconZip() {
        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream(1 << 20);
        java.util.zip.ZipOutputStream zip = null;
        int count = 0;
        try {
            zip = new java.util.zip.ZipOutputStream(buffer);
            java.util.HashSet<String> seen = new java.util.HashSet<String>();
            for (Object candidate : gregtech.api.GregTechAPI.METATILEENTITIES) {
                if (!(candidate instanceof gregtech.api.metatileentity.MetaTileEntity)) continue;
                gregtech.api.metatileentity.MetaTileEntity mte = (gregtech.api.metatileentity.MetaTileEntity) candidate;
                String key = mte.getClass()
                    .getSimpleName();
                if (!seen.add(key)) continue;
                ItemStack form;
                try {
                    form = mte.getStackForm(1);
                } catch (Throwable t) {
                    continue;
                }
                if (form == null) continue;
                net.minecraft.item.Item item = com.gtnhdash.mc.Mc.item(form);
                if (item == null) continue;
                String itemId = "";
                try {
                    cpw.mods.fml.common.registry.GameRegistry.UniqueIdentifier uid = cpw.mods.fml.common.registry.GameRegistry
                        .findUniqueIdentifierFor(item);
                    if (uid != null) itemId = uid.modId + ":" + uid.name;
                } catch (Throwable ignored) {}
                if (itemId.isEmpty()) continue;
                byte[] png = loadIcon(key, null, itemId, com.gtnhdash.mc.Mc.damage(form));
                if (png == null || png.length == 0) continue;
                byte[] casing = readResource("/assets/gtnhdash/casing/t3.png");
                byte[] cube = IsoIcon.render(png, png.length > 2000 ? png : null, png.length > 2000 ? png : null,
                    casing, 256);
                if (cube != null) png = cube;
                zip.putNextEntry(new java.util.zip.ZipEntry("icons/" + key + ".png"));
                zip.write(png);
                zip.closeEntry();
                // Casing/top face, so the card can render a real cube instead of a flat colour.
                byte[] side = sideIcon(item, com.gtnhdash.mc.Mc.damage(form));
                if (side != null) {
                    zip.putNextEntry(new java.util.zip.ZipEntry("icons/" + key + "_side.png"));
                    zip.write(side);
                    zip.closeEntry();
                }
                count++;
            }
            zip.finish();
            zip.close();
        } catch (Throwable t) {
            com.gtnhdash.DashMod.LOG.warn("icon export failed after " + count + " entries", t);
        }
        DashMod.LOG.info("icon export: {} machine icons", Integer.valueOf(count));
        return buffer.toByteArray();
    }

    /** The casing sprite: Block.getIcon(UP, meta) is what the machine looks like from the top. */
    private static byte[] sideIcon(net.minecraft.item.Item item, int meta) {
        try {
            net.minecraft.block.Block block = net.minecraft.block.Block.func_149634_a(item);
            if (block == null) return null;
            net.minecraft.util.IIcon icon = block.func_149691_a(1, meta);
            if (icon == null) return null;
            String path = com.gtnhdash.mc.ClientIcons.toPath(icon.func_94215_i());
            return path == null ? null : readResource(path);
        } catch (Throwable t) {
            return null;
        }
    }

    private void icon(HttpExchange ex) throws IOException {
        try {
            String zhName = stringParam(ex, "zh");
            String modTag = stringParam(ex, "mod");
            if (zhName != null && !zhName.isEmpty() && modTag != null && !modTag.isEmpty()) {
                byte[] tagged = readResource("/assets/gtnhdash/machines/zh/" + zhName + "__" + modTag + ".png");
                if (tagged != null) {
                    send(ex, 200, "image/png", tagged, true);
                    return;
                }
            }
            // English-only environments: translate the English name, then reuse the Chinese-name library
            String enToZhIcon = stringParam(ex, "name");
            if (enToZhIcon != null && !enToZhIcon.isEmpty()) {
                String mapped = com.gtnhdash.data.Lang.byEnglish(enToZhIcon);
                if (mapped != null && !mapped.isEmpty()) {
                    byte[] zhAlias = readResource("/assets/gtnhdash/machines/zh/" + mapped + ".png");
                    if (zhAlias != null) {
                        send(ex, 200, "image/png", zhAlias, true);
                        return;
                    }
                }
            }
            String enName = stringParam(ex, "name");
            if (enName != null && !enName.isEmpty()) {
                byte[] enIcon = readResource("/assets/gtnhdash/machines/en/" + enName + ".png");
                if (enIcon == null) {
                    File ef = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons/en"), enName + ".png");
                    if (ef.isFile()) enIcon = java.nio.file.Files.readAllBytes(ef.toPath());
                }
                if (enIcon != null) {
                    send(ex, 200, "image/png", enIcon, true);
                    return;
                }
            }
            if (zhName != null && !zhName.isEmpty()) {
                byte[] zhIcon = readResource("/assets/gtnhdash/machines/zh/" + zhName + ".png");
                if (zhIcon == null) {
                    File zf = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons/zh"), zhName + ".png");
                    if (zf.isFile()) zhIcon = java.nio.file.Files.readAllBytes(zf.toPath());
                }
                if (zhIcon != null) {
                    send(ex, 200, "image/png", zhIcon, true);
                    return;
                }
            }
        } catch (Throwable ignored) {}
        try {
            String drop = stringParam(ex, "machine");
            String dropMetaIdx = stringParam(ex, "meta");
            if (dropMetaIdx != null && !dropMetaIdx.isEmpty()) {
                byte[] metaJar = readResource("/assets/gtnhdash/machines/meta/" + dropMetaIdx + ".png");
                if (metaJar != null) {
                    send(ex, 200, "image/png", metaJar, true);
                    return;
                }
                File mf = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons"), dropMetaIdx + ".png");
                if (!mf.isFile()) mf = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons/meta"), dropMetaIdx + ".png");
                if (mf.isFile()) {
                    send(ex, 200, "image/png", java.nio.file.Files.readAllBytes(mf.toPath()), true);
                    return;
                }
            }
            if (drop != null && dropMetaIdx != null) {
                int row = com.gtnhdash.data.IconIndex.rowFor(drop, dropMetaIdx);
                if (row > 0) {
                    File rf = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons"), row + ".png");
                    if (rf.isFile()) {
                        send(ex, 200, "image/png", java.nio.file.Files.readAllBytes(rf.toPath()), true);
                        return;
                    }
                }
            }
            String dropMeta = stringParam(ex, "meta");
            if (drop != null && !drop.isEmpty()) {
                File f = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons"), drop + ".png");
                if (!f.isFile() && dropMeta != null) {
                    File fm = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons"), drop + "_" + dropMeta + ".png");
                    if (fm.isFile()) f = fm;
                }
                if (f.isFile()) {
                    send(ex, 200, "image/png", java.nio.file.Files.readAllBytes(f.toPath()), true);
                    return;
                }
            }
        } catch (Throwable ignored) {}
        // bundled class icons and the shared bronze shell are finished 256x256 renders
        try {
            String fin = stringParam(ex, "machine");
            if (fin != null && !fin.isEmpty()) {
                byte[] finishedIcon = readResource("/assets/gtnhdash/machines/" + fin + ".png");
                if (finishedIcon != null) {
                    send(ex, 200, "image/png", finishedIcon, true);
                    return;
                }
            }
        } catch (Throwable ignored) {}
        String item = stringParam(ex, "item");
        if (item == null || item.isEmpty() || item.length() > 128) {
            send(ex, 404, "text/plain; charset=utf-8", "no icon".getBytes(UTF8), false);
            return;
        }
        int meta = intParam(ex, "meta", 0, Short.MIN_VALUE, Short.MAX_VALUE);
        String machine = stringParam(ex, "machine");
        String machineName = stringParam(ex, "name");
        boolean side = "side".equals(stringParam(ex, "kind"));
        boolean iso = "1".equals(stringParam(ex, "iso"));
        int tier = intParam(ex, "tier", 0, 0, 14);
        String tierName = tierNameParam(ex);
        String cacheKey = item + "#" + meta + "#" + (machine == null ? "" : machine) + (side ? "#side" : "")
            + (iso ? "#iso" : "") + "#t" + tier + "#" + tierName + "#" + (machineName == null ? "" : machineName);
        byte[] png = iconCache.get(cacheKey);
        if (png == NO_ICON) {
            send(ex, 404, "text/plain; charset=utf-8", "no icon".getBytes(UTF8), false);
            return;
        }
        if (png == null) {
            byte[] front = loadIcon(machine, machineName, item, meta);
            if (side) {
                png = readResource("/assets/gtnhdash/machines/" + machine + "_side.png");
                if (png == null) png = readResource("/assets/gtnhdash/casing/t" + tier + ".png");
            } else if (iso) {
                // Modernity resource pack: per-tier machine top/side + casing textures.
                byte[] top = readResource("/assets/gtnhdash/pack/machine/MACHINE_" + tierName + "_TOP.png");
                byte[] sideTex = readResource("/assets/gtnhdash/pack/machine/MACHINE_" + tierName + "_SIDE.png");
                byte[] casing = readResource("/assets/gtnhdash/pack/casing/CASING_" + tierName + ".png");
                if (casing == null) casing = readResource("/assets/gtnhdash/casing/t" + tier + ".png");
                if (machine != null && machine.toLowerCase().contains("bronze")) {
                    byte[] bTop = readResource("/assets/gtnhdash/casing/bronze_top.png");
                    byte[] bSide = readResource("/assets/gtnhdash/casing/bronze_side.png");
                    if (bTop != null) top = bTop;
                    if (bSide != null) sideTex = bSide;
                }
                if (front != null && front.length > 2000) {
                    top = front;
                    sideTex = front;
                }
                png = IsoIcon.render(front, top, sideTex, casing, 256);
                if (png == null) png = front;
            } else {
                png = front;
            }
            iconCache.put(cacheKey, png == null ? NO_ICON : png);
        }
        if (png == null) {
            send(ex, 404, "text/plain; charset=utf-8", "no icon".getBytes(UTF8), false);
            return;
        }
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "image/png");
        h.set("Cache-Control", "public, max-age=86400");
        h.set("Content-Length", Integer.toString(png.length));
        ex.sendResponseHeaders(200, png.length);
        if (!"HEAD".equals(ex.getRequestMethod())) {
            OutputStream os = ex.getResponseBody();
            os.write(png);
            os.flush();
        }
    }

    /** "Steam Macerator" -> "STEAM_MACERATOR" / "steam_macerator". */
    /** Tier label from the client, restricted to a safe alphabet (ULV, LV, IV, UXV, ...). */
    private String tierNameParam(HttpExchange ex) {
        String raw = stringParam(ex, "tn");
        if (raw == null) return "ULV";
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < raw.length() && sb.length() < 4; i++) {
            char c = raw.charAt(i);
            if (Character.isLetterOrDigit(c)) sb.append(c);
        }
        return sb.length() == 0 ? "ULV" : sb.toString();
    }

    private static String snake(String name, boolean upper) {
        StringBuilder sb = new StringBuilder(name.length());
        boolean lastUnderscore = true;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!Character.isLetterOrDigit(c)) {
                if (!lastUnderscore && sb.length() > 0) {
                    sb.append('_');
                    lastUnderscore = true;
                }
                continue;
            }
            sb.append(upper ? Character.toUpperCase(c) : Character.toLowerCase(c));
            lastUnderscore = false;
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == '_') end--;
        return sb.substring(0, end);
    }

    /** Splits a class or display name into icon candidate keys, dropping generic prefixes. */
    private static java.util.List<String> iconCandidates(String raw) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (raw == null || raw.isEmpty()) return out;
        StringBuilder spaced = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isUpperCase(c) && i > 0 && Character.isLowerCase(raw.charAt(i - 1))) spaced.append(' ');
            if (c == '_' || c == '-' || c == '.') {
                spaced.append(' ');
                continue;
            }
            spaced.append(c);
        }
        java.util.List<String> tokens = new java.util.ArrayList<String>();
        for (String part : spaced.toString()
            .trim()
            .split("\\s+")) {
            String up = part.toUpperCase();
            if (up.isEmpty()) continue;
            if (up.equals("MTE") || up.equals("MTE_MULTI") || up.equals("BASE") || up.equals("GT") || up.equals("META")
                || up.equals("TILE") || up.equals("ENTITY") || up.equals("LARGE") || up.equals("MULTI")
                || up.equals("BASIC") || up.equals("HIGH") || up.equals("PRESSURE")) {
                continue;
            }
            tokens.add(up);
        }
        for (int start = 0; start < tokens.size(); start++) {
            StringBuilder key = new StringBuilder();
            for (int i = start; i < tokens.size(); i++) {
                if (key.length() > 0) key.append('_');
                key.append(tokens.get(i));
            }
            out.add(key.toString());
        }
        return out;
    }

    /** Tries every plausible iconset path for a machine, across GT and the known GTNH addons. */
    private static byte[] iconsetFor(String machine, String machineName) {
        String[] mods = { "gregtech", "gtnhcommunitymod", "sciencenotleisure", "gtsr", "gtsrmegaturbine",
            "vendingmachine", "gtpp", "gtplusplus", "bartworks", "goodgenerator", "tectech", "gtnl", "gtsteamreborn", "gtnhextlib" };
        String[] dirs = { "iconsets", "iconSets" };
        java.util.List<String> keys = new java.util.ArrayList<String>();
        keys.addAll(iconCandidates(machine));
        keys.addAll(iconCandidates(machineName));
        if (machine != null && !machine.isEmpty()) {
            for (String mod : mods) {
                for (String suffix : new String[] { "_OFF.png", "_ON.png", ".png" }) {
                    byte[] direct = readResource("/assets/" + mod + "/textures/blocks/" + machine + suffix);
                    if (direct != null) return direct;
                }
            }
        }
        for (String mod : mods) {
            for (String dir : dirs) {
                for (String key : keys) {
                    byte[] bytes = readResource(
                        "/assets/" + mod + "/textures/blocks/" + dir + "/OVERLAY_FRONT_" + key + ".png");
                    if (bytes != null) return bytes;
                    // Some addons use one folder per machine: iconsets/furnace_array/OVERLAY_FRONT.png
                    bytes = readResource(
                        "/assets/" + mod + "/textures/blocks/" + dir + "/" + key.toLowerCase() + "/OVERLAY_FRONT.png");
                    if (bytes != null) return bytes;
                    // Plain sprites named after the machine: vending_machine_front_off.png, ...
                    for (String suffix : new String[] { "_front_off.png", "_front.png", "_off.png", "_on.png" }) {
                        bytes = readResource(
                            "/assets/" + mod + "/textures/blocks/" + key.toLowerCase() + suffix);
                        if (bytes != null) return bytes;
                    }
                }
            }
        }
        return null;
    }

    private static byte[] loadIcon(String machine, String machineName, String id, int meta) {

        // 0) static map generated from GregTech's own iconset names (works on dedicated servers)
        if (machine != null && !machine.isEmpty()) {
            // 0a) icons exported from a running client and bundled into the jar
            byte[] bundled = readResource("/assets/gtnhdash/machines/" + machine + ".png");
            if (bundled != null) return bundled;
            // 0b) static map generated from GregTech's own iconset names
            byte[] byClass = iconsetFor(machine, machineName);
            if (byClass != null) return byClass;
            String mapped = IconMap.pathFor(machine);
            if (mapped != null) {
                byte[] bytes = readResource("/assets/gregtech/textures/" + mapped);
                if (bytes != null) return bytes;
            }
        }
        // 0c) derive from the English display name: steam machines and single-block machines
        //     follow predictable file names inside the GT jar (the game's own texture database).
        if (machineName != null && !machineName.isEmpty()) {
            String upper = snake(machineName, true);
            byte[] byName = readResource("/assets/gregtech/textures/blocks/iconsets/OVERLAY_FRONT_" + upper + ".png");
            if (byName != null) return byName;
            byName = readResource(
                "/assets/gregtech/textures/blocks/basicmachines/" + snake(machineName, false) + "/OVERLAY_FRONT.png");
            if (byName != null) return byName;
            byName = readResource("/assets/gregtech/textures/blocks/iconsets/" + upper + ".png");
            if (byName != null) return byName;
            // Addon machines (Twist Space Technology, GTNL, GT Steam Reborn, ...) keep their
            // sprites inside their own jar, so try the owning mod's assets by the same naming rules.
            String ownerMod = "gregtech";
            int splitAt = id == null ? -1 : id.indexOf(":");
            if (splitAt > 0) ownerMod = id.substring(0, splitAt);
            if (!"gregtech".equals(ownerMod) && !"minecraft".equals(ownerMod)) {
                String lower = snake(machineName, false);
                byName = readResource(
                    "/assets/" + ownerMod + "/textures/blocks/iconsets/OVERLAY_FRONT_" + upper + ".png");
                if (byName != null) return byName;
                byName = readResource("/assets/" + ownerMod + "/textures/blocks/" + lower + "/OVERLAY_FRONT.png");
                if (byName != null) return byName;
                byName = readResource("/assets/" + ownerMod + "/textures/blocks/OVERLAY_FRONT_" + upper + ".png");
                if (byName != null) return byName;
                byName = readResource("/assets/" + ownerMod + "/textures/blocks/" + lower + ".png");
                if (byName != null) return byName;
                byName = readResource("/assets/" + ownerMod + "/textures/blocks/iconsets/" + upper + ".png");
                if (byName != null) return byName;
            }
        }

        String mod = "minecraft";
        String name = id;
        int colon = id.indexOf(':');
        if (colon > 0) {
            mod = id.substring(0, colon);
            name = id.substring(colon + 1);
        }
        if (mod.isEmpty() || name.isEmpty() || name.indexOf('.') == 0) return null;

        // 1) GregTech style per-damage sprites: assets/gregtech/textures/items/gt.metaitem.01/32000.png
        byte[] direct = readResource("/assets/" + mod + "/textures/items/" + name + "/" + meta + ".png");
        if (direct != null) return direct;
        // 2) plain item / block sprites
        direct = readResource("/assets/" + mod + "/textures/items/" + name + ".png");
        if (direct != null) return direct;
        direct = readResource("/assets/" + mod + "/textures/blocks/" + name + ".png");
        if (direct != null) return direct;
        // 3) ask the client which sprite this stack really uses (machines, custom renderers)
        if (com.gtnhdash.mc.ClientIcons.available()) {
            String path = com.gtnhdash.mc.ClientIcons.resolve(id, meta);
            if (path != null) return readResource(path);
        }
        return null;
    }

    private static byte[] readResource(String path) {
        InputStream in = WebServer.class.getResourceAsStream(path);
        if (in == null) return null;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } catch (IOException ignored) {
            return null;
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {}
        }
    }

    private String stringParam(HttpExchange ex, String name) {
        String q = ex.getRequestURI()
            .getQuery();
        if (q == null) return null;
        for (String part : q.split("&")) {
            if (!part.startsWith(name + "=")) continue;
            try {
                return java.net.URLDecoder.decode(part.substring(name.length() + 1), "UTF-8");
            } catch (java.io.UnsupportedEncodingException e) {
                return null;
            }
        }
        return null;
    }

    private void login(HttpExchange ex, String method) throws IOException {        if (!"POST".equals(method)) {
            send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
            return;
        }
        String remote = Auth.remote(ex);
        if (auth.throttled(remote)) {
            ex.getResponseHeaders()
                .set("Retry-After", "60");
            send(ex, 429, "application/json; charset=utf-8", "{\"error\":\"too-many-attempts\"}".getBytes(UTF8), false);
            return;
        }
        if (!auth.passwordConfigured()) {
            send(
                ex,
                400,
                "application/json; charset=utf-8",
                "{\"error\":\"password-not-configured\"}".getBytes(UTF8),
                false);
            return;
        }
        String body = readBody(ex);
        String password = Auth.extractPassword(body);
        if (!auth.passwordMatches(password)) {
            auth.recordFailure(remote);
            send(ex, 401, "application/json; charset=utf-8", "{\"error\":\"bad-password\"}".getBytes(UTF8), false);
            return;
        }
        auth.clearFailures(remote);
        ex.getResponseHeaders()
            .set("Set-Cookie", auth.newSessionCookie());
        sendJson(ex, "{\"ok\":true}".getBytes(UTF8));
    }

    private void session(HttpExchange ex) throws IOException {
        Auth.Result who = auth.check(ex);
        Json.Obj o = Json.obj();
        o.put("authenticated", who.ok);
        o.put("via", who.via);
        o.put("passwordConfigured", auth.passwordConfigured());
        o.put("allowLoopback", cfg.allowLoopback);
        o.put("allowIps", cfg.allowIps == null ? "" : cfg.allowIps);
        o.put("remote", Auth.remote(ex));
        o.put("canControl", cfg.allowControl);
        sendJson(ex, Json.bytes(o));
    }

    private void logout(HttpExchange ex, String method) throws IOException {
        if (!"POST".equals(method)) {
            send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
            return;
        }
        ex.getResponseHeaders()
            .set("Set-Cookie", auth.clearSessionCookie());
        sendJson(ex, "{\"ok\":true}".getBytes(UTF8));
    }

    private String readBody(HttpExchange ex) throws IOException {
        int declared = 0;
        String cl = ex.getRequestHeaders()
            .getFirst("Content-Length");
        if (cl != null) {
            try {
                declared = Integer.parseInt(cl);
            } catch (NumberFormatException ignored) {}
        }
        if (declared > MAX_BODY) return null;
        InputStream in = ex.getRequestBody();
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(4096, Math.max(16, declared)));
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            if (out.size() + n > MAX_BODY) return null;
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), UTF8);
    }

    private int intParam(HttpExchange ex, String name, int def, int min, int max) {
        String q = ex.getRequestURI()
            .getQuery();
        if (q == null) return def;
        for (String part : q.split("&")) {
            if (!part.startsWith(name + "=")) continue;
            try {
                int v = Integer.parseInt(part.substring(name.length() + 1));
                return Math.max(min, Math.min(max, v));
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    private void sendJson(HttpExchange ex, byte[] body) throws IOException {
        sendJson(ex, body, null);
    }

    private void sendJson(HttpExchange ex, byte[] body, String etag) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "application/json; charset=utf-8");
        h.set("Cache-Control", "no-store");
        if (etag != null) h.set("ETag", etag);
        boolean gzip = body.length > 1024 && acceptsGzip(
            ex.getRequestHeaders()
                .getFirst("Accept-Encoding"));
        byte[] out = gzip ? gzip(body) : body;
        if (gzip) h.set("Content-Encoding", "gzip");
        h.set("Content-Length", Integer.toString(out.length));
        ex.sendResponseHeaders(200, out.length);
        if (!"HEAD".equals(ex.getRequestMethod())) {
            OutputStream os = ex.getResponseBody();
            os.write(out);
            os.flush();
        }
    }

    /** GET returns the stored look, POST applies form fields (?theme=light&accent=%23ff0000...). */
    /** Every registered GT-family machine with its Chinese name and whether an icon exists. */
    private void catalog(HttpExchange ex) throws IOException {
        Json.Obj root = Json.obj();
        Json.Arr arr = Json.arr();
        int missing = 0;
        try {
            for (Object c : gregtech.api.GregTechAPI.METATILEENTITIES) {
                if (!(c instanceof gregtech.api.metatileentity.MetaTileEntity)) continue;
                gregtech.api.metatileentity.MetaTileEntity mte = (gregtech.api.metatileentity.MetaTileEntity) c;
                String cls = mte.getClass().getSimpleName();
                String name = "";
                String key = "";
                try { name = mte.getLocalName(); } catch (Throwable ignored) {}
                try { key = mte.getLocalNameKey(); } catch (Throwable ignored) {}
                String zh = com.gtnhdash.data.Lang.zh(key);
                if ((zh == null || zh.isEmpty()) && name != null && name.matches(".*[\u4e00-\u9fff].*")) {
                    zh = name; // the client is localised: getLocalName() is already Chinese
                }
                if (zh == null) zh = com.gtnhdash.data.Lang.byEnglish(name);
                String tag = com.gtnhdash.data.MachineService.modTag(mte);
                String iconName = com.gtnhdash.data.Lang.en(key);
                if (iconName == null || iconName.isEmpty()) iconName = name;
                boolean has = false;
                if (zh != null && !zh.isEmpty()) {
                    has = readResource("/assets/gtnhdash/machines/zh/" + zh + "__" + tag + ".png") != null
                        || readResource("/assets/gtnhdash/machines/zh/" + zh + ".png") != null;
                }
                if (!has) missing++;
                int metaId = 0;
                String itemId = "";
                try {
                    net.minecraft.item.ItemStack form = mte.getStackForm(1);
                    if (form != null) {
                        metaId = com.gtnhdash.mc.Mc.damage(form);
                        net.minecraft.item.Item item = com.gtnhdash.mc.Mc.item(form);
                        cpw.mods.fml.common.registry.GameRegistry.UniqueIdentifier uid = cpw.mods.fml.common.registry.GameRegistry
                            .findUniqueIdentifierFor(item);
                        if (uid != null) itemId = uid.modId + ":" + uid.name;
                    }
                } catch (Throwable ignored) {}
                if (!has) {
                    try {
                        has = loadIcon(cls, iconName, itemId, metaId) != null;
                    } catch (Throwable ignored) {}
                }
                arr.add(Json.obj().put("cls", cls).put("name", name).put("zh", zh == null ? "" : zh)
                    .put("mod", tag).put("icon", has).put("item", itemId).put("meta", metaId).put("iconName", iconName));
            }
        } catch (Throwable ignored) {}
        root.put("machines", arr);
        root.put("missing", missing);
        sendJson(ex, Json.bytes(root));
    }
    private void uiEndpoint(HttpExchange ex, String method) throws IOException {
        if ("GET".equals(method) || "HEAD".equals(method)) {
            sendJson(ex, Json.bytes(ui.json()));
            return;
        }
        if (!"POST".equals(method)) {
            send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
            return;
        }
        java.util.Map<String, String> form = parseForm(readBody(ex));
        ui.update(form.get("theme"), form.get("accent"), form.get("background"), form.get("bgOpacity"),
            form.get("bgBlur"), form.get("bgDim"), form.get("motion"));
        sendJson(ex, Json.bytes(ui.json()));
    }

    /** GET streams the uploaded background, POST replaces it with a raw image body, DELETE removes it. */
    private void uiBackground(HttpExchange ex, String method) throws IOException {
        if ("GET".equals(method) || "HEAD".equals(method)) {
            File file = ui.backgroundFile();
            if (file == null) {
                send(ex, 404, "text/plain; charset=utf-8", "no background".getBytes(UTF8), false);
                return;
            }
            byte[] body = java.nio.file.Files.readAllBytes(file.toPath());
            String type = file.getName().endsWith(".png") ? "image/png"
                : file.getName().endsWith(".webp") ? "image/webp" : "image/jpeg";
            ex.getResponseHeaders().set("Cache-Control", "no-cache");
            send(ex, 200, type, body, true);
            return;
        }
        if ("DELETE".equals(method)) {
            ui.clearBackground();
            sendJson(ex, Json.bytes(ui.json()));
            return;
        }
        if (!"POST".equals(method)) {
            send(ex, 405, "text/plain; charset=utf-8", "method".getBytes(UTF8), false);
            return;
        }
        byte[] body = readBytes(ex, 6 * 1024 * 1024);
        String ext = imageExtension(body);
        if (ext == null) {
            send(ex, 415, "application/json; charset=utf-8", "{\"error\":\"unsupported image\"}".getBytes(UTF8), false);
            return;
        }
        String name = "gtnhdash-bg." + ext;
        File out = new File(ui.dir(), name);
        if (!out.getParentFile().isDirectory()) out.getParentFile().mkdirs();
        java.nio.file.Files.write(out.toPath(), body);
        ui.setBackgroundFile(name);
        sendJson(ex, Json.bytes(ui.json()));
    }

    private static String imageExtension(byte[] b) {
        if (b == null || b.length < 12) return null;
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "jpg";
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B'
            && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static java.util.Map<String, String> parseForm(String body) {
        java.util.Map<String, String> out = new java.util.HashMap<String, String>();
        if (body == null || body.isEmpty()) return out;
        for (String pair : body.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            try {
                String key = java.net.URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                String value = java.net.URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                out.put(key, value);
            } catch (Exception ignored) {}
        }
        return out;
    }

    private static byte[] readBytes(HttpExchange ex, int max) throws IOException {
        InputStream in = ex.getRequestBody();
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream(16384);
        byte[] chunk = new byte[8192];
        int n;
        while ((n = in.read(chunk)) > 0) {
            buf.write(chunk, 0, n);
            if (buf.size() > max) throw new IOException("body too large");
        }
        return buf.toByteArray();
    }
    private static void send(HttpExchange ex, int code, String type, byte[] body, boolean cache) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", type);
        h.set("Cache-Control", "no-cache");
        if (code == 204 || body.length == 0) {
            ex.sendResponseHeaders(code, -1);
            return;
        }
        h.set("Content-Length", Integer.toString(body.length));
        ex.sendResponseHeaders(code, body.length);
        if (!"HEAD".equals(ex.getRequestMethod())) {
            OutputStream os = ex.getResponseBody();
            os.write(body);
            os.flush();
        }
    }

    private static void secureHeaders(Headers h) {
        h.set("X-Content-Type-Options", "nosniff");
        h.set("Referrer-Policy", "no-referrer");
        h.set("X-Frame-Options", "DENY");
        h.set(
            "Content-Security-Policy",
            "default-src 'none'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https://mc-heads.net https://crafatar.com https://minotar.net; media-src 'self'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'");
    }

    private static boolean acceptsGzip(String value) {
        if (value == null) return false;
        for (String part : value.split(",")) {
            if (part.trim()
                .toLowerCase()
                .startsWith("gzip")) return true;
        }
        return false;
    }

    private static byte[] gzip(byte[] body) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.length / 2);
        GZIPOutputStream gz = new GZIPOutputStream(out);
        gz.write(body);
        gz.finish();
        gz.close();
        return out.toByteArray();
    }

    private static String md5(byte[] body) {
        try {
            byte[] d = MessageDigest.getInstance("MD5")
                .digest(body);
            StringBuilder sb = new StringBuilder(32);
            for (byte b : d) sb.append(String.format("%02x", b & 0xFF));
            return sb.toString();
        } catch (Exception e) {
            return Long.toHexString(body.length);
        }
    }

    private static Asset asset(String name, String type) {
        try (InputStream in = WebServer.class.getResourceAsStream("/assets/gtnhdash/web/" + name)) {
            if (in == null) {
                DashMod.LOG.error("missing asset in jar: {}", name);
                return new Asset(type, ("asset missing: " + name).getBytes(UTF8));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new Asset(type, out.toByteArray());
        } catch (IOException e) {
            return new Asset(type, ("asset error: " + name).getBytes(UTF8));
        }
    }

    private static final class Asset {

        final String type;
        final byte[] body;

        Asset(String type, byte[] body) {
            this.type = type;
            this.body = body;
        }
    }

    /** AE2 network endpoints. All grid access happens on the server thread. */
    private void ae(HttpExchange ex, String path, String method) throws IOException {
        if (!com.gtnhdash.DashMod.config().allowControl && !path.equals("/api/ae/status")) {
            // listing is always allowed, changing state is not
            if (!path.equals("/api/ae/networks") || !"GET".equals(method)) {
                sendJson(ex, Json.bytes(Json.obj().put("error", "read-only")));
                return;
            }
        }
        if ("/api/ae/networks".equals(path)) {
            if ("GET".equals(method)) {
                Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                    @Override
                    public Json.Obj call() {
                        Json.Arr arr = Json.arr();
                        for (com.gtnhdash.data.AeService.Net n : com.gtnhdash.data.AeService.list()) {
                            arr.add(com.gtnhdash.data.AeService.status(n));
                        }
                        return Json.obj().put("networks", arr);
                    }
                }, 30000L);
                if (r == null) r = Json.obj().put("error", "server-busy");
                sendJson(ex, Json.bytes(r));
                return;
            }
            final String label = stringParam(ex, "label");
            final int dim = floorParam(ex, "dim");
            final int x = floorParam(ex, "x");
            final int y = floorParam(ex, "y");
            final int z = floorParam(ex, "z");
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    try {
                        return com.gtnhdash.data.AeService.add(label, dim, x, y, z);
                    } catch (Throwable t) {
                        System.out.println("[gtnhdash] ae add failed: " + t);
                        return Json.obj().put("error", "add-failed: " + t);
                    }
                }
            }, 30000L);
            if (r == null) {
                System.out.println("[gtnhdash] ae add: server-thread call returned null (tick stalled?)");
                r = Json.obj().put("error", "server-busy");
            }
            sendJson(ex, Json.bytes(r));
            return;
        }
        if ("/api/ae/remove".equals(path)) {
            boolean ok = com.gtnhdash.data.AeService.remove(stringParam(ex, "id"));
            sendJson(ex, Json.bytes(Json.obj().put("ok", ok)));
            return;
        }
        if ("/api/ae/detail".equals(path)) {
            final String id = stringParam(ex, "id");
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    return n == null ? Json.obj().put("error", "unknown-network") : com.gtnhdash.data.AeService.detail(n);
                }
            }, 30000L);
            if (r == null) r = Json.obj().put("error", "server-busy");
            sendJson(ex, Json.bytes(r));
            return;
        }

        if ("/api/ae/providers".equals(path)) {
            final String id = stringParam(ex, "id");
            final String q = stringParam(ex, "q");
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    return n == null ? Json.obj().put("error", "unknown-network")
                        : com.gtnhdash.data.AeService.providers(n, q, "1".equals(stringParam(ex, "refresh")));
                }
            }, 30000L);
            if (r == null) r = Json.obj().put("error", "server-busy");
            sendJson(ex, Json.bytes(r));
            return;
        }
        if ("/api/ae/planpoll".equals(path) || "/api/ae/orderpoll".equals(path)) {
            final String id = stringParam(ex, "id");
            final String token = stringParam(ex, "token");
            final boolean order = "/api/ae/orderpoll".equals(path);
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    if (n == null) return Json.obj().put("error", "unknown-network");
                    try {
                        return order ? com.gtnhdash.data.AeService.orderPoll(n, token)
                            : com.gtnhdash.data.AeService.planPoll(n, token);
                    } catch (Throwable t) {
                        return Json.obj().put("error", String.valueOf(t));
                    }
                }
            }, 20000L);
            if (r == null) r = Json.obj().put("error", "server-busy");
            sendJson(ex, Json.bytes(r));
            return;
        }
        if ("/api/ae/plan".equals(path) || "/api/ae/order".equals(path)) {
            final String id = stringParam(ex, "id");
            final String key = stringParam(ex, "key");
            final long amount = longParam(ex, "amount", 1L);
            final boolean submit = "/api/ae/order".equals(path);
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    if (n == null) return Json.obj().put("error", "unknown-network");
                    try {
                        return submit ? com.gtnhdash.data.AeService.orderStart(n, key, amount)
                            : com.gtnhdash.data.AeService.planStart(n, key, amount);
                    } catch (Throwable t) {
                        return Json.obj().put("error", String.valueOf(t));
                    }
                }
            }, 20000L);
            if (r == null) r = Json.obj().put("error", "server-busy");
            sendJson(ex, Json.bytes(r));
            return;
        }
        if ("/api/ae/tasks".equals(path) || "/api/ae/cancel".equals(path)) {
            final String id = stringParam(ex, "id");
            final String task = stringParam(ex, "task");
            final boolean cancel = "/api/ae/cancel".equals(path);
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    if (n == null) return Json.obj().put("error", "unknown-network");
                    try {
                        return cancel ? com.gtnhdash.data.AeService.cancel(n, task)
                            : com.gtnhdash.data.AeService.tasks(n);
                    } catch (Throwable t) {
                        return Json.obj().put("error", String.valueOf(t));
                    }
                }
            }, 20000L);
            if (r == null) r = Json.obj().put("error", "server-busy");
            sendJson(ex, Json.bytes(r));
            return;
        }
        if ("/api/ae/items".equals(path)) {
            final String id = stringParam(ex, "id");
            final String q = stringParam(ex, "q");
            final String kind = stringParam(ex, "kind");
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    return n == null ? Json.obj().put("error", "unknown-network")
                        : com.gtnhdash.data.AeService.items(n, q, kind, "1".equals(stringParam(ex, "refresh")));
                }
            }, 20000L);
            sendJson(ex, Json.bytes(r == null ? Json.obj().put("error", "timeout") : r));
            return;
        }
        if ("/api/ae/patterns".equals(path)) {
            final String id = stringParam(ex, "id");
            final String q = stringParam(ex, "q");
            Json.Obj r = state.call(new java.util.concurrent.Callable<Json.Obj>() {

                @Override
                public Json.Obj call() {
                    com.gtnhdash.data.AeService.Net n = com.gtnhdash.data.AeService.byId(id);
                    return n == null ? Json.obj().put("error", "unknown-network") : com.gtnhdash.data.AeService.patterns(n, q);
                }
            }, 20000L);
            sendJson(ex, Json.bytes(r == null ? Json.obj().put("error", "timeout") : r));
            return;
        }
        sendJson(ex, Json.bytes(Json.obj().put("error", "not-found")));
    }

    /** Accepts 499, 499.5 and 499,5 style input and floors it to a block coordinate. */
    private int floorParam(HttpExchange ex, String name) {
        String v = stringParam(ex, name);
        if (v == null) return 0;
        v = v.trim().replace(',', '.');
        try {
            return (int) Math.floor(Double.parseDouble(v));
        } catch (Throwable t) {
            return 0;
        }
    }

    private long longParam(HttpExchange ex, String name, long def) {
        String v = stringParam(ex, name);
        if (v == null) return def;
        try {
            return Long.parseLong(v.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    // modules must answer before the session gate: they have their own auth story
    private boolean moduleApi(HttpExchange ex, String path) throws IOException {
        String method = ex.getRequestMethod();
        if ("/api/modules".equals(path) || "/api/modules/reload".equals(path)) {
            boolean reload = "/api/modules/reload".equals(path);
            if (reload && !cfg.allowControl) {
                sendJson(ex, Json.bytes(Json.obj().put("error", "control-disabled")));
                return true;
            }
            if (reload) com.gtnhdash.module.ModuleHost.reload(stringParam(ex, "jar"));
            else com.gtnhdash.module.ModuleHost.sweep(true);
            sendJson(ex, Json.bytes(com.gtnhdash.module.ModuleHost.list()));
            return true;
        }
        if (path.startsWith("/api/ext/")) {
            try {
                cpw.mods.fml.common.FMLLog.info("[gtnhdash] ext request " + method + " " + path);
            } catch (Throwable ignored) {}
            String reqBody = "";
            try {
                reqBody = readBody(ex);
            } catch (Throwable ignored) {}
            String body = com.gtnhdash.module.ModuleHost.handle(method, path, ex.getRequestURI()
                .getQuery(), reqBody);
            if (body != null) {
                sendJson(ex, body.getBytes("UTF-8"));
                return true;
            }
        }
        return false;
    }
}




