package com.gtnhdash.mux;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.Charset;
import java.util.concurrent.atomic.AtomicLong;

/**
 * One TCP port, two protocols.
 *
 * Panel hosts that only forward the game port cannot reach the dashboard, so we listen on that
 * port ourselves: the first bytes decide whether the connection is HTTP (dashboard) or the
 * Minecraft handshake (forwarded untouched to the real server port).
 *
 * Plain java.net on purpose: no Minecraft types, so it can be exercised outside the game.
 */
public final class PortMux {

    private static final Charset ASCII = Charset.forName("ISO-8859-1");
    private static final int SNIFF_LIMIT = 512;

    private final int listenPort;
    private final int backendPort;
    private final int httpPort;

    private volatile ServerSocket server;
    private volatile boolean running;
    private volatile String lastError = "";

    private final AtomicLong connections = new AtomicLong();
    private final AtomicLong httpConnections = new AtomicLong();
    private final AtomicLong mcConnections = new AtomicLong();
    private final AtomicLong errors = new AtomicLong();

    public PortMux(int listenPort, int backendPort, int httpPort) {
        this.listenPort = listenPort;
        this.backendPort = backendPort;
        this.httpPort = httpPort;
    }

    public boolean start() {
        if (running) return true;
        if (!reachable(backendPort)) {
            lastError = "backend " + backendPort + " is not listening; mux disabled (players would be locked out)";
            return false;
        }
        try {
            ServerSocket socket = new ServerSocket();
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(InetAddress.getByName("0.0.0.0"), listenPort), 128);
            server = socket;
            running = true;
        } catch (IOException e) {
            lastError = "cannot bind mux port " + listenPort + ": " + e.getMessage();
            return false;
        }
        Thread acceptor = new Thread(new Runnable() {

            @Override
            public void run() {
                acceptLoop();
            }
        }, "gtnhdash-mux");
        acceptor.setDaemon(true);
        acceptor.start();
        return true;
    }

    public void stop() {
        running = false;
        ServerSocket socket = server;
        server = null;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    public boolean isRunning() {
        return running;
    }

    public String lastError() {
        return lastError;
    }

    public long connections() {
        return connections.get();
    }

    public long httpConnections() {
        return httpConnections.get();
    }

    public long mcConnections() {
        return mcConnections.get();
    }

    public long errors() {
        return errors.get();
    }

    // ------------------------------------------------------------------ internals

    private void acceptLoop() {
        while (running) {
            ServerSocket socket = server;
            if (socket == null) return;
            try {
                final Socket client = socket.accept();
                Thread worker = new Thread(new Runnable() {

                    @Override
                    public void run() {
                        handle(client);
                    }
                }, "gtnhdash-mux-conn");
                worker.setDaemon(true);
                worker.start();
            } catch (IOException e) {
                if (running) errors.incrementAndGet();
            }
        }
    }

    private void handle(Socket client) {
        connections.incrementAndGet();
        Socket upstream = null;
        try {
            client.setTcpNoDelay(true);
            client.setSoTimeout(5000);
            InputStream in = client.getInputStream();

            byte[] head = new byte[SNIFF_LIMIT];
            int len = in.read(head);
            if (len <= 0) return;

            int offset = 0;
            // Some hosts prepend a PROXY header; keep it for Minecraft, strip it for HTTP.
            if (len >= 6 && "PROXY ".equals(new String(head, 0, 6, ASCII))) {
                int end = indexOfCrlf(head, len);
                while (end < 0 && len < SNIFF_LIMIT) {
                    int more = in.read(head, len, SNIFF_LIMIT - len);
                    if (more <= 0) break;
                    len += more;
                    end = indexOfCrlf(head, len);
                }
                if (end >= 0) offset = end + 2;
            }

            boolean http = looksLikeHttp(head, offset, len);
            int targetPort = http ? httpPort : backendPort;
            upstream = new Socket();
            upstream.setTcpNoDelay(true);
            upstream.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), targetPort), 3000);

            OutputStream out = upstream.getOutputStream();
            if (http && offset > 0) {
                out.write(head, offset, len - offset);
            } else {
                out.write(head, 0, len);
            }
            out.flush();

            if (http) httpConnections.incrementAndGet();
            else mcConnections.incrementAndGet();

            client.setSoTimeout(0);
            pipeBothWays(client, upstream);
        } catch (Throwable t) {
            errors.incrementAndGet();
            closeQuietly(upstream);
            closeQuietly(client);
        }
    }

    private static void pipeBothWays(final Socket client, final Socket upstream) {
        Thread up = new Thread(new Runnable() {

            @Override
            public void run() {
                copy(client, upstream);
            }
        }, "gtnhdash-mux-up");
        up.setDaemon(true);
        up.start();
        copy(upstream, client);
    }

    private static void copy(Socket from, Socket to) {
        byte[] buffer = new byte[8192];
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
                out.flush();
            }
        } catch (Throwable ignored) {
            // connection closed by either side
        } finally {
            closeQuietly(from);
            closeQuietly(to);
        }
    }

    private static boolean looksLikeHttp(byte[] head, int offset, int len) {
        int available = len - offset;
        if (available < 3) return false;
        String prefix = new String(head, offset, Math.min(8, available), ASCII);
        char first = prefix.charAt(0);
        if (first != 'G' && first != 'P' && first != 'H' && first != 'D' && first != 'O' && first != 'T'
            && first != 'C') {
            return false; // Minecraft starts with a small varint packet length
        }
        if (available < 8) {
            // Too short to be sure (e.g. slow client); treat as HTTP only for known 3-char verbs + space.
            return prefix.startsWith("GET") || prefix.startsWith("PUT") || prefix.startsWith("POS")
                || prefix.startsWith("HEA") || prefix.startsWith("DEL") || prefix.startsWith("OPT");
        }
        return prefix.startsWith("GET ") || prefix.startsWith("POST ") || prefix.startsWith("HEAD ")
            || prefix.startsWith("PUT ") || prefix.startsWith("DELETE ") || prefix.startsWith("OPTIONS ")
            || prefix.startsWith("PATCH ") || prefix.startsWith("CONNECT ") || prefix.startsWith("TRACE ");
    }

    private static int indexOfCrlf(byte[] data, int len) {
        for (int i = 0; i + 1 < len; i++) {
            if (data[i] == '\r' && data[i + 1] == '\n') return i;
        }
        return -1;
    }

    private static boolean reachable(int port) {
        Socket probe = new Socket();
        try {
            probe.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 1200);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            closeQuietly(probe);
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) return;
        try {
            socket.close();
        } catch (IOException ignored) {}
    }
}
