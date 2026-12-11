package com.gtnhdash.web;

import java.io.UnsupportedEncodingException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.gtnhdash.DashConfig;
import com.sun.net.httpserver.HttpExchange;

/**
 * Session based auth for the panel.
 *
 * A browser never types a token: it either arrives through a one-click {@code ?token=} link
 * (which is exchanged for an HttpOnly cookie and stripped from the URL), or it comes from an
 * allow-listed address, or it signs in with the configured password. Raw Bearer tokens keep
 * working for scripts and curl.
 */
public final class Auth {

    public static final String COOKIE = "gtnhdash_session";
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int MAX_FAILURES = 6;
    private static final long FAILURE_WINDOW_MS = 60_000L;

    public static final class Result {

        public final boolean ok;
        /** cookie | token | ip | password | none */
        public final String via;

        Result(boolean ok, String via) {
            this.ok = ok;
            this.via = via;
        }

        static final Result NONE = new Result(false, "none");
    }

    private final byte[] key;
    private final String password;
    private final int sessionMinutes;
    private final List<int[]> v4Ranges = new ArrayList<int[]>();
    private final List<byte[]> v6Exact = new ArrayList<byte[]>();
    private final boolean loopbackAlways;
    private final ConcurrentHashMap<String, long[]> failures = new ConcurrentHashMap<String, long[]>();

    public Auth(DashConfig cfg) {
        this.key = (cfg.token == null ? "" : cfg.token).getBytes(UTF8);
        this.password = cfg.password == null ? "" : cfg.password;
        this.sessionMinutes = Math.max(10, cfg.sessionMinutes);
        this.loopbackAlways = cfg.allowLoopback;
        for (String raw : (cfg.allowIps == null ? "" : cfg.allowIps).split(",")) {
            String s = raw.trim();
            if (s.isEmpty()) continue;
            addRange(s);
        }
    }

    public boolean passwordConfigured() {
        return !password.isEmpty();
    }

    // ------------------------------------------------------------------ request auth

    public Result check(HttpExchange ex) {
        InetAddress remote = ex.getRemoteAddress()
            .getAddress();
        // Port-reuse (Netty sniffer) makes every browser look like 127.0.0.1; the relay injects the
        // real address, but only trust it when the peer really is loopback and the header is marked.
        String forwarded = forwardedIp(ex);
        if (forwarded != null) {
            try {
                remote = InetAddress.getByName(forwarded);
            } catch (Exception ignored) {}
        }
        if (loopbackAlways && remote != null && remote.isLoopbackAddress()) return new Result(true, "ip");
        if (matchesAllowList(remote)) return new Result(true, "ip");
        if (bearer(ex)) return new Result(true, "token");
        if (validSession(ex)) return new Result(true, "cookie");
        return Result.NONE;
    }

    /** Real client address injected by the Netty relay, or null when the request is direct. */
    private static String forwardedIp(HttpExchange ex) {
        try {
            if (!"1".equals(
                ex.getRequestHeaders()
                    .getFirst("X-GTNH-Mux"))) {
                return null;
            }
            if (!ex.getRemoteAddress()
                .getAddress()
                .isLoopbackAddress()) {
                return null; // a remote peer must not be able to spoof the header
            }
            String ip = ex.getRequestHeaders()
                .getFirst("X-GTNH-Real-IP");
            if (ip == null || ip.isEmpty() || ip.length() > 64) return null;
            return ip;
        } catch (Exception e) {
            return null;
        }
    }

    private boolean bearer(HttpExchange ex) {
        List<String> values = ex.getRequestHeaders()
            .get("Authorization");
        if (values != null && values.size() == 1) {
            String v = values.get(0);
            if (v.startsWith("Bearer ") && constantEquals(v.substring(7)
                .trim())) return true;
        }
        String query = ex.getRequestURI()
            .getQuery();
        if (query != null) {
            for (String part : query.split("&")) {
                if (part.startsWith("token=") && constantEquals(part.substring(6))) return true;
            }
        }
        return false;
    }

    public boolean queryTokenValid(HttpExchange ex) {
        String query = ex.getRequestURI()
            .getQuery();
        if (query == null) return false;
        for (String part : query.split("&")) {
            if (part.startsWith("token=") && constantEquals(part.substring(6))) return true;
        }
        return false;
    }

    private boolean constantEquals(String candidate) {
        if (key.length == 0 || candidate == null) return false;
        return MessageDigest.isEqual(key, candidate.getBytes(UTF8));
    }

    // ------------------------------------------------------------------ sessions

    public String newSessionCookie() {
        long expiry = System.currentTimeMillis() / 1000L + sessionMinutes * 60L;
        String payload = "v1." + expiry;
        return COOKIE + "=" + payload + "." + sign(payload) + "; Path=/; HttpOnly; SameSite=Strict; Max-Age="
            + (sessionMinutes * 60);
    }

    public String clearSessionCookie() {
        return COOKIE + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0";
    }

    public boolean validSession(HttpExchange ex) {
        String raw = cookie(ex, COOKIE);
        if (raw == null) return false;
        String[] parts = raw.split("\\.");
        if (parts.length != 3 || !"v1".equals(parts[0])) return false;
        long expiry;
        try {
            expiry = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (expiry < System.currentTimeMillis() / 1000L) return false;
        String expected = sign("v1." + parts[1]);
        return MessageDigest.isEqual(
            expected.getBytes(UTF8),
            parts[2].getBytes(UTF8));
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] out = mac.doFinal(payload.getBytes(UTF8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : out) sb.append(String.format("%02x", b & 0xFF));
            return sb.toString();
        } catch (Exception e) {
            return "invalid";
        }
    }

    public static String cookie(HttpExchange ex, String name) {
        List<String> headers = ex.getRequestHeaders()
            .get("Cookie");
        if (headers == null) return null;
        for (String header : headers) {
            for (String part : header.split(";")) {
                String trimmed = part.trim();
                if (trimmed.startsWith(name + "=")) return trimmed.substring(name.length() + 1);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ password login

    public boolean passwordMatches(String candidate) {
        if (password.isEmpty() || candidate == null) return false;
        return MessageDigest.isEqual(
            password.getBytes(UTF8),
            candidate.getBytes(UTF8));
    }

    public boolean throttled(String remote) {
        long[] state = failures.get(remote);
        if (state == null) return false;
        long now = System.currentTimeMillis();
        if (now - state[1] > FAILURE_WINDOW_MS) {
            failures.remove(remote);
            return false;
        }
        return state[0] >= MAX_FAILURES;
    }

    public void recordFailure(String remote) {
        long now = System.currentTimeMillis();
        long[] state = failures.get(remote);
        if (state == null || now - state[1] > FAILURE_WINDOW_MS) state = new long[] { 0L, now };
        state[0]++;
        state[1] = now;
        failures.put(remote, state);
    }

    public void clearFailures(String remote) {
        failures.remove(remote);
    }

    /** Accepts {"password":"..."} or password=... (url-encoded). */
    public static String extractPassword(String body) {
        if (body == null) return null;
        String trimmed = body.trim();
        if (trimmed.startsWith("{")) {
            int idx = trimmed.indexOf("\"password\"");
            if (idx < 0) return null;
            int colon = trimmed.indexOf(':', idx);
            if (colon < 0) return null;
            int start = trimmed.indexOf('"', colon);
            if (start < 0) return null;
            StringBuilder sb = new StringBuilder();
            for (int i = start + 1; i < trimmed.length(); i++) {
                char c = trimmed.charAt(i);
                if (c == '\\' && i + 1 < trimmed.length()) {
                    sb.append(trimmed.charAt(++i));
                    continue;
                }
                if (c == '"') break;
                sb.append(c);
            }
            return sb.toString();
        }
        for (String part : trimmed.split("&")) {
            if (!part.startsWith("password=")) continue;
            try {
                return URLDecoder.decode(part.substring("password=".length()), "UTF-8");
            } catch (UnsupportedEncodingException e) {
                return null;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ ip allow list

    private void addRange(String spec) {
        try {
            int slash = spec.indexOf('/');
            if (slash < 0) {
                InetAddress addr = InetAddress.getByName(spec);
                byte[] raw = addr.getAddress();
                if (raw.length == 4) v4Ranges.add(new int[] { toInt(raw), -1 });
                else v6Exact.add(raw);
                return;
            }
            String host = spec.substring(0, slash);
            int prefix = Integer.parseInt(spec.substring(slash + 1));
            InetAddress addr = InetAddress.getByName(host);
            byte[] raw = addr.getAddress();
            if (raw.length == 4 && prefix >= 0 && prefix <= 32) {
                int base = toInt(raw);
                int mask = prefix == 0 ? 0 : (-1 << (32 - prefix));
                v4Ranges.add(new int[] { base & mask, mask });
            }
        } catch (Exception ignored) {
            // A malformed allowIps entry must never widen access.
        }
    }

    private boolean matchesAllowList(InetAddress addr) {
        if (addr == null) return false;
        for (byte[] exact : v6Exact) {
            if (addr instanceof Inet6Address && java.util.Arrays.equals(exact, addr.getAddress())) return true;
        }
        if (!(addr instanceof Inet4Address)) return false;
        int value = toInt(addr.getAddress());
        for (int[] range : v4Ranges) {
            if (range[1] == -1) {
                if (value == range[0]) return true;
            } else if ((value & range[1]) == range[0]) return true;
        }
        return false;
    }

    private static int toInt(byte[] raw) {
        return ((raw[0] & 0xFF) << 24) | ((raw[1] & 0xFF) << 16) | ((raw[2] & 0xFF) << 8) | (raw[3] & 0xFF);
    }

    public static boolean csrfOk(HttpExchange ex) {
        String header = ex.getRequestHeaders()
            .getFirst("X-GTNH-Dash");
        return "1".equals(header);
    }

    public static String remote(HttpExchange ex) {
        String forwarded = forwardedIp(ex);
        if (forwarded != null) return forwarded;
        try {
            return ex.getRemoteAddress()
                .getAddress()
                .getHostAddress();
        } catch (Exception e) {
            return "?";
        }
    }
}
