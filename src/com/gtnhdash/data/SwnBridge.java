package com.gtnhdash.data;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.world.World;

import com.miaokatze.gtswn.api.monitor.AEMonitorSnapshot;
import com.miaokatze.gtswn.api.monitor.GtswnApi;
import com.miaokatze.gtswn.api.monitor.HistorySample;
import com.miaokatze.gtswn.api.monitor.HistoryWindow;
import com.miaokatze.gtswn.api.monitor.IGtswnMonitorApi;
import com.miaokatze.gtswn.api.monitor.NetworkSnapshot;

import cpw.mods.fml.common.Loader;

/**
 * Optional GTSWN integration (compile-time optional dependency, runtime guarded).
 * Every entry point swallows Throwable: a GTSWN update must never take the dashboard down.
 */
public final class SwnBridge {

    private SwnBridge() {}

    public static boolean available() {
        try {
            return Loader.isModLoaded("gtswn");
        } catch (Throwable t) {
            return false;
        }
    }

    public static String version() {
        try {
            return Loader.instance()
                .getIndexedModList()
                .get("gtswn")
                .getVersion();
        } catch (Throwable t) {
            return "?";
        }
    }

    public static final class Snapshot {

        public BigInteger eu = BigInteger.ZERO;
        public double eut;
        public boolean online;
        public long tick;
    }

    public static Snapshot snapshot(UUID owner) {
        if (owner == null) return null;
        try {
            IGtswnMonitorApi api = GtswnApi.getMonitorApi();
            Optional<NetworkSnapshot> opt = api.getNetworkSnapshot(owner);
            if (!opt.isPresent()) return null;
            NetworkSnapshot s = opt.get();
            Snapshot out = new Snapshot();
            out.eu = s.euStored == null ? BigInteger.ZERO : s.euStored;
            out.eut = s.eut;
            out.online = s.online;
            out.tick = s.sampleTick;
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** @return points as {tick, eu, rate}; empty when GTSWN has no data. */
    public static List<double[]> history(UUID owner, int window) {
        List<double[]> out = new ArrayList<double[]>();
        if (owner == null || window < 0 || window > 7) return out;
        try {
            Optional<HistoryWindow> opt = GtswnApi.getMonitorApi()
                .getNetworkHistory(owner, window);
            if (!opt.isPresent()) return out;
            for (HistorySample s : opt.get().samples) {
                out.add(
                    new double[] { s.tick, s.value == null ? 0d : s.value.doubleValue(),
                        Double.isNaN(s.rate) ? 0d : s.rate });
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static Double averageEut(UUID owner, int window) {
        if (owner == null || window < 0 || window > 7) return null;
        try {
            Optional<Double> opt = GtswnApi.getMonitorApi()
                .getNetworkAverageEut(owner, window);
            return opt.isPresent() ? opt.get() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Keeps GTSWN sampling the owner's grid (5 minute activity window). Safe to call repeatedly. */
    public static boolean activate(UUID owner) {
        if (owner == null) return false;
        try {
            return GtswnApi.getControlApi()
                .activateNetworkDataset(owner);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean requestSample(UUID owner) {
        if (owner == null) return false;
        try {
            return GtswnApi.getControlApi()
                .requestNetworkSample(owner);
        } catch (Throwable t) {
            return false;
        }
    }

    public static AEMonitorSnapshot aeSnapshot(World world, String panelKey) {
        if (world == null || panelKey == null || panelKey.isEmpty()) return null;
        try {
            Optional<AEMonitorSnapshot> opt = GtswnApi.getMonitorApi()
                .getAEMonitorSnapshot(world, panelKey);
            return opt.isPresent() ? opt.get() : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
