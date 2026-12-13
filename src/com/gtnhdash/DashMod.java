package com.gtnhdash;

import java.io.File;

import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.gtnhdash.command.CommandDash;
import com.gtnhdash.data.DashboardState;
import com.gtnhdash.data.ServerTickHandler;
import com.gtnhdash.web.WebServer;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;

@Mod(
    modid = DashMod.MODID,
    name = "GTNH Remote Dashboard",
    version = DashMod.VERSION,
    acceptableRemoteVersions = "*",
    dependencies = "required-after:gregtech")
public class DashMod {

    public static final String MODID = "gtnhdash";
    public static final String VERSION = "1.0.0";
    public static final String BUILD = "2026-12-13-d";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @Mod.Instance(MODID)
    public static DashMod instance;

    private static DashConfig config;
    private static WebServer web;
    private static DashboardState state;
    private static ServerTickHandler tickHandler;
    private static com.gtnhdash.mux.PortMux mux;
    private static String muxError = "";
    private static volatile int actualWebPort;
    private static volatile String webError = "";

    public static int actualWebPort() {
        return actualWebPort == 0 ? config.port : actualWebPort;
    }

    public static String webError() {
        return webError;
    }

    public static com.gtnhdash.mux.PortMux mux() {
        return mux;
    }

    /** Empty when the mux is running or was never enabled; otherwise the reason it failed. */
    public static String muxError() {
        return muxError;
    }

    public static DashConfig config() {
        return config;
    }

    public static WebServer web() {
        return web;
    }

    public static DashboardState state() {
        return state;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        File cfg = new File(
            event.getSuggestedConfigurationFile()
                .getParentFile(),
            "gtnhdash.cfg");
        config = DashConfig.load(cfg);
        LOG.info("Config at {}", cfg.getAbsolutePath());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!config.enabled || !config.startInMainMenu) return;
        if (!FMLCommonHandler.instance()
            .getSide()
            .isClient()) return;
        ensureState();
        startModules();
        web = new WebServer(config, state);
        try {
            web.start();
            actualWebPort = web.actualPort();
            webError = "";
            LOG.info(
                "Dashboard listening at the main menu on http://{}:{}",
                config.bindAddress,
                Integer.valueOf(actualWebPort));
        } catch (Exception e) {
            webError = e.getMessage() == null ? e.getClass()
                .getSimpleName() : e.getMessage();
            LOG.error("Could not start dashboard web server on port " + config.port + ": " + webError);
            web = null;
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandDash());
        ensureState();
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        startModules();
        if (!config.enabled || web != null) return;
        web = new WebServer(config, state);
        try {
            web.start();
            actualWebPort = web.actualPort();
            webError = "";
            LOG.info(
                "Dashboard listening on http://{}:{}  (token: see /gtnhdash token)",
                config.bindAddress,
                Integer.valueOf(actualWebPort));
            logAccessHints();
        } catch (Exception e) {
            webError = e.getMessage() == null ? e.getClass()
                .getSimpleName() : e.getMessage();
            LOG.error("Could not start dashboard web server on port " + config.port + ": " + webError);
            web = null;
        }
        if (config.muxNetty) {
            com.gtnhdash.mux.HttpSniffer.configure(true, "127.0.0.1", web == null ? config.port : actualWebPort);
            LOG.info(
                "Netty sniffer active on the Minecraft port (HTTP -> 127.0.0.1:{})",
                Integer.valueOf(web == null ? config.port : actualWebPort));
        } else if (config.muxEnabled) {
            mux = new com.gtnhdash.mux.PortMux(config.muxListenPort, config.muxBackendPort, config.port);
            if (mux.start()) {
                muxError = "";
                LOG.info(
                    "Port mux listening on {} (HTTP -> {}, Minecraft -> {})",
                    Integer.valueOf(config.muxListenPort),
                    Integer.valueOf(config.port),
                    Integer.valueOf(config.muxBackendPort));
            } else {
                muxError = mux.lastError();
                LOG.error("Port mux not started: {}", muxError);
                mux = null;
            }
        } else {
            muxError = "";
        }
    }

    /** Panel/container hosts usually map an external port to an internal one; show both sides. */
    private static void logAccessHints() {
        try {
            if (!"0.0.0.0".equals(config.bindAddress) && !"::".equals(config.bindAddress)) {
                LOG.info("Dashboard bound to {} only; set web.bindAddress=0.0.0.0 for a panel/remote host.",
                    config.bindAddress);
                return;
            }
            java.util.Enumeration<java.net.NetworkInterface> ifaces = java.net.NetworkInterface
                .getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                java.net.NetworkInterface iface = ifaces.nextElement();
                if (!iface.isUp() || iface.isLoopback()) continue;
                java.util.Enumeration<java.net.InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    java.net.InetAddress addr = addrs.nextElement();
                    if (addr.isLoopbackAddress()) continue;
                    String host = addr.getHostAddress();
                    int pct = host.indexOf('%');
                    if (pct > 0) host = host.substring(0, pct);
                    LOG.info("Dashboard reachable at http://{}:{} (if the host/panel forwards this port)",
                        host, Integer.valueOf(config.port));
                }
            }
        } catch (Throwable ignored) {}
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        com.gtnhdash.mux.HttpSniffer.configure(false, "127.0.0.1", config.port);
        if (mux != null) {
            mux.stop();
            mux = null;
        }
        if (web != null) {
            web.stop();
            web = null;
        }
        if (tickHandler != null) {
            FMLCommonHandler.instance()
                .bus()
                .unregister(tickHandler);
            MinecraftForge.EVENT_BUS.unregister(tickHandler);
            tickHandler = null;
        }
        if (state != null) {
            state.shutdown();
            state = null;
        }
    }

    private static void ensureState() {
        if (state == null) state = new DashboardState(config);
        if (tickHandler == null) {
            tickHandler = new ServerTickHandler(state, config);
            FMLCommonHandler.instance()
                .bus()
                .register(tickHandler);
            MinecraftForge.EVENT_BUS.register(tickHandler);
        }
    }

    private static void startModules() {
        try {
            java.io.File dir = cpw.mods.fml.common.Loader.instance()
                .getConfigDir();
            com.gtnhdash.module.ModuleHost.start(dir, config.allowControl);
        } catch (Throwable t) {
            LOG.warn("module host not started: " + t);
        }
    }
}

