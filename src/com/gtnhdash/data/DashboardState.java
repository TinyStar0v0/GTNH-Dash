package com.gtnhdash.data;

import java.math.BigInteger;
import java.nio.charset.Charset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.minecraft.world.World;
import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.server.MinecraftServer;

import com.gtnhdash.DashConfig;
import com.gtnhdash.DashMod;
import com.gtnhdash.mc.Mc;
import com.gtnhdash.web.Json;

/**
 * Server-thread owned snapshot cache. HTTP threads only touch the volatile payload, and any work
 * that needs world state is queued through {@link #call(Callable, long)}.
 */
public final class DashboardState {

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private final DashConfig cfg;
    private final MachineMeta machineMeta;
    private final ArrayDeque<long[]> euHistory = new ArrayDeque<long[]>();
    private final ConcurrentLinkedQueue<ServerCall> calls = new ConcurrentLinkedQueue<ServerCall>();

    private volatile byte[] payload = "{\"booting\":true}".getBytes(UTF8);
    private volatile long generatedAt;
    private volatile int revision;
    private volatile int machineCount;
    private volatile double tps = 20d;
    private volatile double tickMs = 50d;
    private volatile long uptimeTicks;
    private volatile boolean dirty = true;
    private volatile boolean gtswn;
    private volatile UUID owner;
    private volatile String ownerName = "";
    private volatile long tickCalls;

    private final ArrayDeque<Alert> alerts = new ArrayDeque<Alert>();
    private final java.util.Map<String, String> lastShutdown = new java.util.HashMap<String, String>();
    private final java.util.Map<String, Watch> lastWatch = new java.util.HashMap<String, Watch>();
    private final java.util.Map<String, Boolean> starved = new java.util.HashMap<String, Boolean>();
    private long alertSeq;

    private final AtomicLong controlCount = new AtomicLong();
    private long tick;
    private long lastNanos;

    public DashboardState(DashConfig cfg) {
        this.cfg = cfg;
        this.gtswn = SwnBridge.available();
        this.machineMeta = new MachineMeta(cfg.file().getParentFile());
    }

    public long ticks() {
        return tickCalls;
    }

    /**
     * Builds the initial (world-less) state. Safe off the server thread: only called while no
     * integrated/dedicated server exists, when no world state can be touched.
     */
    public void ensureBooted() {
        if (generatedAt != 0L) return;
        try {
            if (Mc.server() != null) return; // a world exists: the server tick owns the snapshot
        } catch (Throwable t) {
            return; // no usable Minecraft runtime (e.g. standalone tests)
        }
        rebuild(null);
    }

    public void shutdown() {
        calls.clear();
        payload = "{\"stopped\":true}".getBytes(UTF8);
    }

    public byte[] payload() {
        return payload;
    }

    public long generatedAt() {
        return generatedAt;
    }

    public int machineCount() {
        return machineCount;
    }

    public boolean gtswn() {
        return gtswn;
    }

    public long controlCount() {
        return controlCount.get();
    }

    // ------------------------------------------------------------------ server tick

    public void tick(MinecraftServer server) {
        tick++;
        tickCalls++;
        uptimeTicks++;
        timing();
        drainCalls();
        try {
            com.gtnhdash.data.AeService.tick();
            com.gtnhdash.data.AeService.tickItems();
            com.gtnhdash.module.ModuleHost.tick();
        } catch (Throwable ignored) {}
        if (tick % Math.max(20, cfg.historySampleTicks) == 0) sampleEu(server);
        if (dirty || tick % Math.max(10, cfg.scanIntervalTicks) == 0) {
            dirty = false;
            rebuild(server);
        }
    }

    private void timing() {
        long now = System.nanoTime();
        if (lastNanos != 0L) {
            double ms = (now - lastNanos) / 1_000_000d;
            tickMs = tickMs * 0.9d + ms * 0.1d;
            tps = Math.min(20d, 1000d / Math.max(1d, tickMs));
        }
        lastNanos = now;
    }

    private void drainCalls() {
        ServerCall call;
        while ((call = calls.poll()) != null) {
            try {
                call.value = call.task.call();
            } catch (Throwable t) {
                call.error = t;
            } finally {
                call.latch.countDown();
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T call(Callable<T> task, long timeoutMs) {
        ServerCall call = new ServerCall(task);
        calls.add(call);
        try {
            if (!call.latch.await(timeoutMs, TimeUnit.MILLISECONDS)) return null;
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
            return null;
        }
        return (T) call.value;
    }

    // ------------------------------------------------------------------ history

    private void sampleEu(MinecraftServer server) {
        UUID who = NetworkService.defaultOwner(server, cfg.defaultOwnerName);
        owner = who;
        if (who == null) return;
        try {
            BigInteger eu = gregtech.common.misc.WirelessNetworkManager.getUserEU(who);
            long v = eu == null ? 0L
                : eu.bitLength() > 62 ? Long.MAX_VALUE : eu.longValue();
            euHistory.addLast(new long[] { uptimeTicks, v });
            while (euHistory.size() > Math.max(60, cfg.historyPoints)) euHistory.removeFirst();
        } catch (Throwable ignored) {}
    }

    // ------------------------------------------------------------------ snapshot

    private void rebuild(MinecraftServer server) {
        try {
            List<MachineView> machines = MachineService.scan(server, Math.max(50, cfg.machineLimit));
            machineCount = machines.size();
            if (owner == null) owner = NetworkService.defaultOwner(server, cfg.defaultOwnerName);
            ownerName = NetworkService.ownerName(server, owner);

            Json.Arr machineArr = Json.arr();
            Json.Arr dims = Json.arr();
            List<Integer> dimList = new ArrayList<Integer>();
            int running = 0, idle = 0, stopped = 0, unformed = 0, disabled = 0;
                long totalEuT = 0L, totalBuffer = 0L, totalGen = 0L;
            for (MachineView m : machines) {
                if (!dimList.contains(Integer.valueOf(m.dim))) dimList.add(Integer.valueOf(m.dim));
                if ("running".equals(m.status)) running++;
                else if ("idle".equals(m.status)) idle++;
                else if ("stopped".equals(m.status)) stopped++;
                else if ("unformed".equals(m.status)) unformed++;
                else if ("disabled".equals(m.status)) disabled++;
                totalEuT += m.euT;
                totalBuffer += m.buffer;
                // totalGen declared below
                watchMachine(m);
                machineArr.add(machine(m));
            }
            Collections.sort(dimList);
            for (Integer d : dimList) {
                dims.add(Json.obj().put("dim", d.intValue())
                    .put("name", dimName(server, d.intValue())));
            }

            Json.Obj root = Json.obj();
            root.put("generatedAt", System.currentTimeMillis());
            root.put("revision", ++revision);
            root.put("server", server(server));
            root.put("dims", dims);
            root.put("network", network(owner, ownerName, 0));
            root.put("summary", Json.obj().put("machines", machines.size())
                .put("running", running)
                .put("idle", idle)
                .put("stopped", stopped)
                .put("unformed", unformed)
                .put("disabled", disabled)
                .put("euT", totalEuT)
                .put("buffer", totalBuffer)
                .put("gen", totalGen));
            root.put("machines", machineArr);
            root.put("players", PlayerService.players(server, false)); // inventory view removed from the panel
            root.put("alerts", alertJson());
            root.put("alertSeq", alertSeq);
            root.put("meta", machineMeta.json());

            payload = Json.bytes(root);
            generatedAt = System.currentTimeMillis();
        } catch (Throwable t) {
            DashMod.LOG.error("snapshot rebuild failed", t);
        }
    }

    private Json.Obj server(MinecraftServer srv) {
        Json.Obj o = Json.obj();
        o.put("tps", round(tps, 2));
        o.put("tickMs", round(tickMs, 2));
        o.put("uptimeTicks", uptimeTicks);
        o.put("players", PlayerService.online(srv)
            .size());
        o.put("modVersion", DashMod.VERSION);
        o.put("build", DashMod.BUILD);
        o.put("gtswn", gtswn);
        o.put("gtswnVersion", gtswn ? SwnBridge.version() : "");
        o.put("allowControl", cfg.allowControl);
        o.put("exposeInventories", cfg.exposeInventories);
        o.put("scanIntervalTicks", cfg.scanIntervalTicks);
        o.put("controls", controlCount.get());
        o.put("memUsedMB", Mc.memUsedMB());
        o.put("memMaxMB", Mc.memMaxMB());
        int chunks = 0, entities = 0;
        if (srv != null) {
            try {
                for (World w : Mc.worlds(srv)) {
                    int c = Mc.chunks(w);
                    int e = Mc.entities(w);
                    if (c > 0) chunks += c;
                    if (e > 0) entities += e;
                }
            } catch (Throwable ignored) {}
        }
        o.put("chunks", chunks);
        o.put("entities", entities);
        if (srv != null) {
            try {
                o.put("worldTime", Mc.worldTime(Mc.world(srv, 0)));
            } catch (Throwable ignored) {}
        }
        return o;
    }

    private Json.Obj machine(MachineView m) {
        Json.Obj o = Json.obj();
        o.put("id", m.id());
        o.put("name", m.name);
        o.put("nameZh", m.nameZh == null || m.nameZh.isEmpty() ? m.name : m.nameZh);
        o.put("kind", m.kind);
        o.put("category", m.category);
        o.put("mod", m.mod);
        o.put("iconName", m.iconName);
        o.put("gen", m.gen);
        o.put("dim", m.dim);
        o.put("x", m.x);
        o.put("y", m.y);
        o.put("z", m.z);
        o.put("owner", m.owner);
        o.put("ownerName", m.ownerName);
        o.put("status", m.status);
        o.put("active", m.active);
        o.put("enabled", m.enabled);
        o.put("formed", m.formed);
        o.put("progress", m.progress);
        o.put("total", m.total);
        o.put("euT", m.euT);
        o.put("buffer", m.buffer);
        o.put("capacity", m.capacity);
        o.put("output", m.output);
        o.put("recipe", m.recipe);
        o.put("shutdown", m.shutdown);
        o.put("shutdownId", m.shutdownId);
        o.put("iconItem", m.iconItem);
        o.put("iconMeta", m.iconMeta);
        o.put("iconKey", m.iconKey);
        o.put("tier", m.tier);
        o.put("tierName", MachineService.tierName(m.tier));
        o.put("voltage", m.voltage);
        o.put("amps", m.amps);
        Json.Arr info = Json.arr();
        for (String s : m.info) info.add(s);
        o.put("info", info);
        return o;
    }

    /**
     * Two ways a machine can "trip":
     *  1. GT reports a shutdown reason that is a power loss (multiblocks that call stopMachine);
     *  2. the machine simply stalls: it was running, progress stopped, and its buffer cannot pay
     *     for another tick. Many multiblocks do this instead of setting a shutdown reason.
     * Each episode fires exactly once and re-arms when the machine runs again.
     */
    private void watchMachine(MachineView m) {
        Watch previous = lastWatch.put(m.id(), new Watch(m));

        String previousReason = lastShutdown.put(m.id(), m.shutdownId);
        boolean reasonLoss = m.shutdownId != null && !m.shutdownId.isEmpty()
            && !m.shutdownId.equals(previousReason)
            && isPowerLoss(m.shutdownId, m.shutdown);
        if (reasonLoss) {
            fireAlert(m, m.shutdown, m.shutdownId);
            starved.put(m.id(), Boolean.TRUE);
            return;
        }

        boolean running = "running".equals(m.status);
        if (running) {
            starved.remove(m.id());
            return;
        }
        if (previous == null || !"running".equals(previous.status)) return;
        if (previous.total <= 0 || m.total <= 0) return;
        if (m.progress != previous.progress) return;
        long oneTick = Math.max(1L, previous.euT > 0 ? previous.euT : m.euT);
        boolean tooPoor = m.buffer < oneTick || (m.euT == 0 && previous.euT > 0);
        if (!tooPoor) return;
        if (Boolean.TRUE.equals(starved.get(m.id()))) return;
        starved.put(m.id(), Boolean.TRUE);
        fireAlert(m, "鐢靛姏涓嶈冻", "energy_starved");
    }

    private void fireAlert(MachineView m, String reason, String reasonId) {
        Alert alert = new Alert();
        alert.seq = ++alertSeq;
        alert.machine = m.id();
        alert.name = m.nameZh == null || m.nameZh.isEmpty() ? m.name : m.nameZh;
        alert.reason = reason;
        alert.shutdownId = reasonId;
        alert.at = System.currentTimeMillis();
        alert.dim = m.dim;
        alert.x = m.x;
        alert.y = m.y;
        alert.z = m.z;
        addAlert(alert);
    }

    private static boolean isPowerLoss(String id, String display) {
        String lower = (id + " " + (display == null ? "" : display)).toLowerCase();
        return lower.indexOf("power_loss") >= 0 || lower.indexOf("power loss") >= 0
            || lower.indexOf("powerfail") >= 0 || lower.indexOf("no power") >= 0
            || lower.indexOf("insufficient") >= 0 || lower.indexOf("out of energy") >= 0
            || lower.indexOf("鐢靛姏") >= 0 || lower.indexOf("鑳介噺涓嶈冻") >= 0;
    }

    private static final class Watch {

        final String status;
        final int progress, total, euT;
        final long buffer;

        Watch(MachineView m) {
            this.status = m.status;
            this.progress = m.progress;
            this.total = m.total;
            this.euT = m.euT;
            this.buffer = m.buffer;
        }
    }

    /** Test hook: pushes one synthetic alert so the browser sound can be verified on demand. */
    public Json.Obj injectTestAlert() {
        Alert alert = new Alert();
        alert.seq = ++alertSeq;
        alert.machine = "test";
        alert.name = "娴嬭瘯鏈哄櫒";
        alert.reason = "鐢靛姏涓嶈冻";
        alert.shutdownId = "energy_starved";
        alert.at = System.currentTimeMillis();
        addAlert(alert);
        return Json.obj().put("ok", true)
            .put("seq", alert.seq);
    }

    private Json.Arr alertJson() {
        Json.Arr arr = Json.arr();
        for (Alert a : alerts) {
            arr.add(
                Json.obj().put("seq", a.seq)
                    .put("machine", a.machine)
                    .put("name", a.name)
                    .put("reason", a.reason)
                    .put("shutdownId", a.shutdownId)
                    .put("at", a.at)
                    .put("dim", a.dim)
                    .put("x", a.x)
                    .put("y", a.y)
                    .put("z", a.z));
        }
        return arr;
    }

    private static final class Alert {

        long seq, at;
        String machine, name, reason, shutdownId;
        int dim, x, y, z;
    }

    private Json.Obj network(UUID who, String whoName, int window) {
        NetworkService.Data d = NetworkService.read(who, whoName, window, euHistory);
        Json.Obj o = Json.obj();
        o.put("owner", d.owner);
        o.put("ownerName", d.ownerName);
        o.put("eu", d.eu.toString());
        o.put("eut", round(d.eut, 2));
        o.put("avgEut", round(d.avg, 2));
        o.put("hasAvg", d.hasAvg);
        o.put("source", d.source);
        o.put("online", d.online);
        o.put("sampleTick", d.sampleTick);
        o.put("window", d.window);
        o.put("windowName", NetworkService.WINDOW_NAMES[d.window]);
        // Both interfaces are surfaced side by side: the exact GT pool and GTSWN's sampled view.
        o.put("hasNative", d.hasNative);
        o.put("hasSwn", d.hasSwn);
        o.put("swnEu", d.swnEu.toString());
        o.put("swnEut", round(d.swnEut, 2));
        o.put("swnOnline", d.swnOnline);
        o.put("swnTick", d.swnTick);
        o.put("drift", d.drift.toString());
        if (!d.error.isEmpty()) o.put("error", d.error);
        o.put("points", points(d.points));
        o.put("ticksBetweenTransfer", gregtech.common.misc.WirelessNetworkManager.ticks_between_energy_addition);
        o.put("energyAdditions", gregtech.common.misc.WirelessNetworkManager.number_of_energy_additions);
        return o;
    }

    private static Json.Arr points(List<double[]> pts) {
        Json.Arr arr = Json.arr();
        for (double[] p : pts) {
            Json.Arr one = Json.arr();
            one.add(p[0]);
            one.add(round(p[1], 2));
            one.add(round(p[2], 2));
            arr.add(one);
        }
        return arr;
    }

    // ------------------------------------------------------------------ on-demand calls

    /** Served from the HTTP thread, executed on the server thread. */
    public Json.Obj control(final List<String> ids, final boolean start) {
        if (!cfg.allowControl) {
            return Json.obj().put("ok", 0)
                .put("error", "control-disabled");
        }
        Json.Obj res = call(new Callable<Json.Obj>() {

            @Override
            public Json.Obj call() {
                return doControl(ids, start);
            }
        }, 5000L);
        return res == null ? Json.obj().put("ok", 0)
            .put("error", "server-timeout") : res;
    }

    private Json.Obj doControl(List<String> ids, boolean start) {
        MinecraftServer server = Mc.server();
        Json.Arr results = Json.arr();
        int ok = 0;
        List<String> safe = ids == null ? Collections.<String>emptyList() : new ArrayList<String>(ids);
        for (String id : safe) {
            String msg = MachineService.setWorking(server, id, start);
            boolean success = "ok".equals(msg);
            if (success) ok++;
            results.add(Json.obj().put("id", id)
                .put("ok", success)
                .put("message", msg));
        }
        controlCount.addAndGet(ok);
        dirty = true;
        return Json.obj().put("action", start ? "start" : "stop")
            .put("ok", ok)
            .put("total", safe.size())
            .put("results", results);
    }

    /** On-demand network snapshot for a specific history window. */
    public Json.Obj networkFor(final int window) {
        Json.Obj res = call(new Callable<Json.Obj>() {

            @Override
            public Json.Obj call() {
                UUID who = owner != null ? owner : NetworkService.defaultOwner(Mc.server(), cfg.defaultOwnerName);
                String name = NetworkService.ownerName(Mc.server(), who);
                if (SwnBridge.available()) SwnBridge.activate(who);
                return network(who, name, window);
            }
        }, 4000L);
        return res == null ? Json.obj().put("error", "server-timeout") : res;
    }

    /** Keeps the GTSWN dataset sampling for the current owner. */
    public boolean activateNetwork() {
        Boolean ok = call(new Callable<Boolean>() {

            @Override
            public Boolean call() {
                UUID who = owner != null ? owner : NetworkService.defaultOwner(Mc.server(), cfg.defaultOwnerName);
                return Boolean.valueOf(SwnBridge.activate(who));
            }
        }, 3000L);
        return ok != null && ok.booleanValue();
    }

    public Json.Obj playerInventory(final String uuid) {
        Json.Obj res = call(new Callable<Json.Obj>() {

            @Override
            public Json.Obj call() {
                MinecraftServer server = Mc.server();
                for (Object o : PlayerService.online(server)) {
                    net.minecraft.entity.player.EntityPlayerMP p = (net.minecraft.entity.player.EntityPlayerMP) o;
                    if (Mc.uuid(p)
                        .toString()
                        .equals(uuid)) {
                        Json.Obj out = PlayerService.player(p, false);
                        out.put("inventory", PlayerService.inventory(p));
                        return out;
                    }
                }
                return Json.obj().put("error", "not-found");
            }
        }, 3000L);
        return res == null ? Json.obj().put("error", "server-timeout") : res;
    }

    private static String dimName(MinecraftServer server, int dim) {
        try {
            return Mc.dimName(Mc.world(server, dim));
        } catch (Throwable t) {
            return "DIM" + dim;
        }
    }

    private static double round(double v, int places) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0d;
        double p = Math.pow(10, places);
        return Math.round(v * p) / p;
    }

    private static final class ServerCall {

        final Callable<?> task;
        final CountDownLatch latch = new CountDownLatch(1);
        volatile Object value;
        volatile Throwable error;

        ServerCall(Callable<?> task) {
            this.task = task;
        }
    }

    /** Utility for tests: drop all queued work. */
    public void clearQueue() {
        calls.clear();
    }

    public Iterator<long[]> historyIterator() {
        return euHistory.iterator();
    }

    // ------------------------------------------------------------------ alerts: ring buffer, disk, webhook

    private void addAlert(Alert alert) {
        alerts.addLast(alert);
        while (alerts.size() > 200) alerts.removeFirst();
        persistAlert(alert);
        pushWebhook(alert);
    }

    private synchronized void persistAlert(Alert a) {
        try {
            java.io.File dir = cfg.file() == null ? null : cfg.file().getParentFile();
            if (dir == null) return;
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.FileWriter w = new java.io.FileWriter(new java.io.File(dir, "gtnhdash-alerts.log"), true);
            try {
                w.write(a.seq + "|" + a.at + "|" + a.machine + "|" + a.name + "|" + a.reason + "|" + a.dim + "|" + a.x
                    + "|" + a.y + "|" + a.z + "\n");
            } finally {
                w.close();
            }
        } catch (Throwable ignored) {}
    }

    /** Fire-and-forget POST so a slow webhook can never stall the server tick. */
    private void pushWebhook(final Alert a) {
        final String url = cfg.webhookUrl;
        if (url == null || url.trim().isEmpty()) return;
        final String text = "[" + a.name + "] " + a.reason + " @ " + a.dim + " " + a.x + "," + a.y + "," + a.z;
        Thread thread = new Thread(new Runnable() {

            @Override
            public void run() {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url.trim())
                        .openConnection();
                    c.setRequestMethod("POST");
                    c.setConnectTimeout(4000);
                    c.setReadTimeout(4000);
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    String body = "{\"text\":\"" + text.replace("\"", "'") + "\",\"machine\":\"" + a.machine
                        + "\",\"name\":\"" + a.name.replace("\"", "'") + "\",\"reason\":\"" + a.reason.replace("\"", "'")
                        + "\",\"at\":" + a.at + "}";
                    byte[] bytes = body.getBytes(UTF8);
                    c.setFixedLengthStreamingMode(bytes.length);
                    c.getOutputStream()
                        .write(bytes);
                    c.getResponseCode();
                    c.disconnect();
                } catch (Throwable ignored) {}
            }
        }, "gtnhdash-webhook");
        thread.setDaemon(true);
        thread.start();
    }

    public MachineMeta machineMeta() {
        return machineMeta;
    }

    public synchronized Json.Arr alertsJson() {
        return alertJson();
    }

    public synchronized long alertSeqValue() {
        return alertSeq;
    }

    public synchronized void clearAlerts() {
        alerts.clear();
        dirty = true;
    }
}
