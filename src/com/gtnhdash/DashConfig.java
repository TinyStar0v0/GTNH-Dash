package com.gtnhdash;

import java.io.File;
import java.security.SecureRandom;

import net.minecraftforge.common.config.Configuration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Forge config + a token that is generated once and never leaves the server unless asked for. */
public final class DashConfig {

    private static final Logger LOG = LogManager.getLogger("gtnhdash");

    public boolean enabled = true;
    public String bindAddress = "127.0.0.1";
    public int port = 8777;
    public String token = "";
    public boolean allowControl = true;
    public int scanIntervalTicks = 100;
    public int machineLimit = 1500;
    public int historyPoints = 720;
    /** AE pattern-provider scan work per server tick (higher = faster scan, more ms per tick). */
    public int aeScanPerTick = 48;
    public int historySampleTicks = 100;
    public String defaultOwnerName = "";
    public boolean exposeInventories = true;
    /** Start the web server at mod init (client main menu) instead of waiting for a world. */
    public boolean startInMainMenu = false;
    /** Panel login password. Empty = only token links / allow-listed IPs can sign in. */
    public String password = "";
    /** Comma separated IP / CIDR list trusted without any token (e.g. 127.0.0.1,192.168.1.0/24). */
    public String allowIps = "";
    /** How long a browser cookie session stays valid. */
    public int sessionMinutes = 720;
    /** Treat loopback as trusted so a local browser never needs to log in. */
    public boolean allowLoopback = true;
    /** Panel hosts that only forward the game port: multiplex HTTP onto it. */
    public boolean muxEnabled = false;
    public int muxListenPort = 25565;
    public int muxBackendPort = 25566;
    /** Sniff HTTP on Minecraft's own listening port (no extra port, no server.properties change). */
    public boolean muxNetty = false;
    /** If web.port is taken, try the next few ports instead of refusing to start. */
    public boolean portAutoFallback = true;
    /** Extra lowercase class-name substrings to hide from the machine list (comma separated). */
    public String machineBlacklist = "";
    public String langMods = "";
    /** Optional webhook URL: alerts are POSTed as JSON {"text": "..."} to it. */
    public String webhookUrl = "";

    private final File file;
    private Configuration cfg;

    private DashConfig(File file) {
        this.file = file;
    }

    /** Instance with built-in defaults, for tests and for code paths that never touch a config file. */
    public static DashConfig defaults() {
        DashConfig c = new DashConfig(null);
        c.token = randomToken();
        return c;
    }

    public static DashConfig load(File file) {
        DashConfig c = new DashConfig(file);
        Configuration cfg = new Configuration(file);
        try {
            cfg.load();
            c.cfg = cfg;
            c.enabled = cfg.getBoolean("enabled", "web", true, "Enable the embedded dashboard web server.");
            c.bindAddress = cfg.getString(
                "bindAddress",
                "web",
                "127.0.0.1",
                "Bind address. Keep 127.0.0.1 and put a TLS reverse proxy in front if you need remote access.");
            c.port = cfg.getInt("port", "web", 8777, 1024, 65535, "HTTP port (loopback only by default).");
            c.token = cfg.getString("token", "web", "", "Bearer token. Leave empty to generate one on first start.");
            c.allowControl = cfg
                .getBoolean("allowControl", "security", true, "Allow POST /api/machines/control (start/stop).");
            c.exposeInventories = cfg.getBoolean(
                "exposeInventories",
                "security",
                true,
                "Include player inventories in /api/state. Disable for stricter privacy.");
            c.scanIntervalTicks = cfg.getInt(
                "scanIntervalTicks",
                "performance",
                40,
                10,
                1200,
                "How often the machine/player snapshot is rebuilt (ticks). 40 = 2s.");
            c.machineLimit = cfg.getInt("machineLimit", "performance", 1500, 50, 20000, "Hard cap on machines per snapshot.");
            c.historySampleTicks = cfg.getInt(
                "historySampleTicks",
                "performance",
                100,
                20,
                1200,
                "Fallback EU sampling period in ticks when GTSWN history is unavailable.");
            c.historyPoints = cfg.getInt("historyPoints", "performance", 720, 60, 20000, "Fallback EU ring buffer size.");
    c.aeScanPerTick = cfg.getInt(
        "aeScanPerTick",
        "performance",
        48,
        4,
        500,
        "AE pattern providers scanned per server tick (larger = faster scan, more ms per tick).");
            c.defaultOwnerName = cfg.getString(
                "defaultOwnerName",
                "general",
                "",
                "Which player's wireless grid is shown by default. Empty = first online player.");
            c.startInMainMenu = cfg.getBoolean(
                "startInMainMenu",
                "web",
                false,
                "Client only: start the panel at the main menu (shows an empty state until a world is loaded).");
            c.password = cfg.getString(
                "password",
                "security",
                "",
                "Panel login password (no token typing needed). Empty disables password login.");
            c.allowIps = cfg.getString(
                "allowIps",
                "security",
                "",
                "Comma separated IP/CIDR trusted without login, e.g. 127.0.0.1,192.168.1.0/24,10.0.0.5");
            c.sessionMinutes = cfg.getInt(
                "sessionMinutes",
                "security",
                720,
                10,
                43200,
                "How long a browser login cookie stays valid (minutes).");
            c.muxEnabled = cfg.getBoolean(
                "enabled",
                "mux",
                false,
                "Listen on the game port and forward MC traffic to mux.backendPort while serving HTTP on the same port.");
            c.muxListenPort = cfg.getInt("listenPort", "mux", 25565, 1, 65535, "Port players connect to (the one the panel forwards).");
            c.muxBackendPort = cfg.getInt("backendPort", "mux", 25566, 1, 65535, "Real Minecraft server-port (server.properties).");
            c.webhookUrl = cfg.getString(
                "webhook",
                "alerts",
                "",
                "POST alert JSON to this URL (Telegram bot / Bark / Slack / custom).");
            c.portAutoFallback = cfg.getBoolean(
                "portAutoFallback",
                "web",
                true,
                "If web.port is taken, try the next ports instead of refusing to start.");
            c.machineBlacklist = cfg.getString(
                "blacklist",
                "machines",
                "",
                "Extra class-name substrings to hide, comma separated (e.g. craftingtables).");
            c.muxNetty = cfg.getBoolean(
                "netty",
                "mux",
                false,
                "Sniff HTTP on the Minecraft port itself (mixin hook; no extra port, no server.properties change).");
            c.allowLoopback = cfg.getBoolean(
                "allowLoopback",
                "security",
                true,
                "Let loopback (127.0.0.1/::1) use the panel without any login.");
            if (c.token == null || c.token.trim()
                .isEmpty()) {
                c.token = randomToken();
                cfg.get("web", "token", "").set(c.token);
                LOG.info("Generated dashboard token (see /gtnhdash token)");
            }
            cfg.save();
        } catch (Exception e) {
            LOG.error("Could not load dashboard config, using defaults", e);
            if (c.token == null || c.token.isEmpty()) c.token = randomToken();
        } finally {
            cfg.save();
        }
        return c;
    }

    public void save() {
        if (cfg == null) return;
        try {
            cfg.get("web", "enabled", true).set(enabled);
            cfg.get("web", "bindAddress", "127.0.0.1").set(bindAddress);
            cfg.get("web", "port", 8777).set(port);
            cfg.get("web", "token", "").set(token);
            cfg.get("security", "allowControl", true).set(allowControl);
            cfg.get("security", "exposeInventories", true).set(exposeInventories);
            cfg.get("performance", "scanIntervalTicks", 100).set(scanIntervalTicks);
    cfg.get("performance", "aeScanPerTick", 48).set(aeScanPerTick);
            cfg.get("performance", "machineLimit", 1500).set(machineLimit);
            cfg.get("general", "defaultOwnerName", "").set(defaultOwnerName);
            cfg.get("web", "startInMainMenu", false).set(startInMainMenu);
            cfg.get("security", "password", "").set(password);
            cfg.get("security", "allowIps", "").set(allowIps);
            cfg.get("security", "sessionMinutes", 720).set(sessionMinutes);
            cfg.get("security", "allowLoopback", true).set(allowLoopback);
            cfg.get("mux", "enabled", false).set(muxEnabled);
            cfg.get("mux", "listenPort", 25565).set(muxListenPort);
            cfg.get("mux", "backendPort", 25566).set(muxBackendPort);
            cfg.get("mux", "netty", false).set(muxNetty);
            cfg.get("web", "portAutoFallback", true).set(portAutoFallback);
            cfg.get("machines", "blacklist", "").set(machineBlacklist);
            cfg.get("alerts", "webhook", "").set(webhookUrl);
            cfg.save();
        } catch (Exception e) {
            LOG.warn("Could not save dashboard config", e);
        }
    }

    public File file() {
        return file;
    }

    private static String randomToken() {
        SecureRandom rnd = new SecureRandom();
        byte[] raw = new byte[24];
        rnd.nextBytes(raw);
        StringBuilder sb = new StringBuilder(48);
        for (byte b : raw) sb.append(String.format("%02x", b & 0xFF));
        return sb.toString();
    }
}
