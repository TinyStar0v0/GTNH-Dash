package mods.tps;

import com.gtnhdash.module.DashModule;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.Deque;

/** Samples server TPS once per second and exposes the last five minutes. */
public class TpsModule implements DashModule {

    private static final int MAX = 300;

    private static final class Sample {

        long t;
        double tps;
        double ms;
    }

    private final Deque<Sample> samples = new ArrayDeque<Sample>();
    private ModuleContext ctx;

    public String id() { return "tps"; }
    public String name() { return "\u670d\u52a1\u5668 TPS"; }

    public NavPage page() {
        return new NavPage("tps", "TPS \u76d1\u63a7",
            "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linejoin='round'><path d='M3 17l5-6 3.5 3.5L16 8l5 5'/><path d='M3 21h18'/></svg>");
    }

    public void init(ModuleContext c) {
        this.ctx = c;
        c.route("series", (m, q, b) -> dump());
    }

    public void tick() {
        double ms = tickMs();
        Sample s = new Sample();
        s.t = System.currentTimeMillis();
        s.ms = ms;
        s.tps = ms > 0 ? Math.min(20.0, 1000.0 / ms) : 20.0;
        synchronized (samples) {
            samples.addLast(s);
            while (samples.size() > MAX) samples.removeFirst();
        }
    }

    public String status() {
        Sample last;
        synchronized (samples) { last = samples.peekLast(); }
        return last == null ? "\u91c7\u6837\u4e2d" : String.format(java.util.Locale.ROOT, "%.2f TPS", last.tps);
    }

    /** Average milliseconds per tick from the server's own 100-tick history. */
    private static double tickMs() {
        try {
            Object server = cpw.mods.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
            if (server == null) return 50.0;
            Field f = null;
            for (Class<?> c = server.getClass(); c != null && f == null; c = c.getSuperclass()) {
                for (Field cand : c.getDeclaredFields()) {
                    if (cand.getType() == long[].class) {
                        f = cand;
                        break;
                    }
                    if (cand.getName().startsWith("tickTimeArray")) {
                        f = cand;
                        break;
                    }
                }
            }
            if (f == null) return 50.0;
            f.setAccessible(true);
            long[] arr = (long[]) f.get(server);
            if (arr == null || arr.length == 0) return 50.0;
            long sum = 0;
            int n = 0;
            for (long v : arr) {
                if (v > 0) {
                    sum += v;
                    n++;
                }
            }
            if (n == 0) return 50.0;
            return (sum / (double) n) / 1_000_000.0;
        } catch (Throwable t) {
            return 50.0;
        }
    }

    private String dump() {
        StringBuilder sb = new StringBuilder("{\"points\":[");
        double sum = 0;
        double min = 20;
        int n = 0;
        synchronized (samples) {
            for (Sample s : samples) {
                if (n > 0) sb.append(',');
                sb.append("{\"t\":").append(s.t)
                    .append(",\"tps\":").append(String.format(java.util.Locale.ROOT, "%.2f", s.tps))
                    .append(",\"ms\":").append(String.format(java.util.Locale.ROOT, "%.2f", s.ms))
                    .append('}');
                sum += s.tps;
                min = Math.min(min, s.tps);
                n++;
            }
        }
        sb.append("],\"count\":").append(n)
            .append(",\"avg\":").append(String.format(java.util.Locale.ROOT, "%.2f", n == 0 ? 0 : sum / n))
            .append(",\"min\":").append(String.format(java.util.Locale.ROOT, "%.2f", n == 0 ? 0 : min))
            .append('}');
        return sb.toString();
    }
}
