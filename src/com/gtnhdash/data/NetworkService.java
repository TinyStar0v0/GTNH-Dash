package com.gtnhdash.data;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;

import com.gtnhdash.mc.Mc;

import gregtech.common.misc.WirelessNetworkManager;

/** Wireless EU reads: GTSWN sample/history when available, raw GT pool otherwise. */
public final class NetworkService {

    public static final String[] WINDOW_NAMES = { "5m", "1h", "8h", "24h", "7d", "1M", "3M", "1Y" };

    private NetworkService() {}

    public static final class Data {

        public String owner = "";
        public String ownerName = "";
        public BigInteger eu = BigInteger.ZERO;
        public double eut;
        public double avg;
        public boolean hasAvg;
        public String source = "native";
        public boolean online;
        public long sampleTick;
        public int window;
        public List<double[]> points = new ArrayList<double[]>();
        public String error = "";
        /**
         * GTSWN's sampled view of the same grid. Both interfaces are read on every refresh, so the
         * panel can show the authoritative GT balance next to GTSWN's sampled one instead of
         * silently picking a winner.
         */
        public boolean hasSwn;
        public BigInteger swnEu = BigInteger.ZERO;
        public double swnEut;
        public boolean swnOnline;
        public long swnTick;
        /** GT pool minus GTSWN's sampled balance; 0 when only one source is available. */
        public BigInteger drift = BigInteger.ZERO;
        public boolean hasNative;
    }

    public static Data read(UUID owner, String ownerName, int window, ArrayDeque<long[]> local) {
        Data d = new Data();
        d.owner = owner == null ? "" : owner.toString();
        d.ownerName = ownerName == null ? "" : ownerName;
        d.window = window < 0 || window > 7 ? 0 : window;
        if (owner == null) {
            d.error = "no-owner";
            return d;
        }

        // 1) GT's own pool: the exact, authoritative balance. Read unconditionally so the panel
        //    always has a number even while GTSWN is idle or between samples.
        try {
            BigInteger eu = WirelessNetworkManager.getUserEU(owner);
            d.eu = eu == null ? BigInteger.ZERO : eu;
            d.hasNative = true;
        } catch (Throwable t) {
            d.hasNative = false;
        }

        // 2) GTSWN's sampled view: EU/t, 8 history windows, sampling liveness. Additive, not a
        //    replacement -- when both work we keep both and report the drift between them.
        boolean swn = false;
        if (SwnBridge.available()) {
            SwnBridge.Snapshot snap = SwnBridge.snapshot(owner);
            if (snap != null) {
                swn = true;
                d.hasSwn = true;
                d.swnEu = snap.eu;
                d.swnEut = snap.eut;
                d.swnOnline = snap.online;
                d.swnTick = snap.tick;
                d.eut = snap.eut;
                d.online = snap.online;
                d.sampleTick = snap.tick;
                d.points = SwnBridge.history(owner, d.window);
                Double avg = SwnBridge.averageEut(owner, d.window);
                if (avg != null) {
                    d.avg = avg.doubleValue();
                    d.hasAvg = true;
                } else if (!d.points.isEmpty()) {
                    d.avg = averageRate(d.points);
                    d.hasAvg = true;
                }
            }
        }

        if (!d.hasNative && !swn) {
            d.source = "none";
            d.error = "gt-unavailable";
            return d;
        }

        // With GTSWN present we prefer its sampled balance for the headline (it is what the
        // history chart is built from), but we still expose the exact pool beside it.
        if (swn) {
            d.source = "gtswn";
            d.drift = d.hasNative ? d.eu.subtract(d.swnEu) : BigInteger.ZERO;
            if (d.points.isEmpty()) d.points = localPoints(local, d.window);
            return d;
        }

        // 3) GTSWN absent/idle: the raw GT pool plus our own rolling samples.
        d.source = "native";
        d.points = localPoints(local, d.window);
        if (!d.points.isEmpty()) {
            double[] last = d.points.get(d.points.size() - 1);
            d.eut = last[2];
            d.sampleTick = (long) last[0];
        }
        d.avg = averageRate(d.points);
        d.hasAvg = !d.points.isEmpty();
        d.online = true;
        return d;
    }

    private static List<double[]> localPoints(ArrayDeque<long[]> local, int window) {
        List<double[]> out = new ArrayList<double[]>();
        if (local == null) return out;
        long cut = cutTick(local, window);
        double prevEu = Double.NaN;
        long prevTick = -1;
        for (long[] s : local) {
            if (s[0] < cut) continue;
            double rate = 0d;
            if (prevTick >= 0 && s[0] > prevTick) {
                rate = (s[1] - prevEu) / ((s[0] - prevTick) / 20d);
            }
            out.add(new double[] { s[0], s[1], rate });
            prevEu = s[1];
            prevTick = s[0];
        }
        return out;
    }

    private static long cutTick(ArrayDeque<long[]> local, int window) {
        if (local == null || local.isEmpty()) return 0L;
        long newest = local.peekLast()[0];
        // window ids: 5m,1h,8h,24h,7d,1M,3M,1Y (in ticks, 20t/s)
        long[] ticks = { 6000L, 72000L, 576000L, 1728000L, 12096000L, 51840000L, 155520000L, 622080000L };
        int w = window < 0 || window > 7 ? 0 : window;
        return Math.max(0L, newest - ticks[w]);
    }

    private static double averageRate(List<double[]> points) {
        if (points == null || points.isEmpty()) return 0d;
        double sum = 0d;
        int n = 0;
        for (double[] p : points) {
            if (Double.isNaN(p[2]) || Double.isInfinite(p[2])) continue;
            sum += p[2];
            n++;
        }
        return n == 0 ? 0d : sum / n;
    }

    /** Server main thread only. */
    public static UUID defaultOwner(MinecraftServer server, String preferredName) {
        if (server == null) return null;
        try {
            List<?> players = Mc.players(server);
            if (players == null || players.isEmpty()) return null;
            if (preferredName != null && !preferredName.isEmpty()) {
                for (Object o : players) {
                    net.minecraft.entity.player.EntityPlayerMP p = (net.minecraft.entity.player.EntityPlayerMP) o;
                    if (preferredName.equalsIgnoreCase(Mc.name(p))) return Mc.uuid(p);
                }
            }
            net.minecraft.entity.player.EntityPlayerMP first = (net.minecraft.entity.player.EntityPlayerMP) players
                .get(0);
            return Mc.uuid(first);
        } catch (Throwable t) {
            return null;
        }
    }

    public static String ownerName(MinecraftServer server, UUID owner) {
        if (server == null || owner == null) return "";
        try {
            for (Object o : Mc.players(server)) {
                net.minecraft.entity.player.EntityPlayerMP p = (net.minecraft.entity.player.EntityPlayerMP) o;
                if (owner.equals(Mc.uuid(p))) return Mc.name(p);
            }
        } catch (Throwable ignored) {}
        return "";
    }
}
