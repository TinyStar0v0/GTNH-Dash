package com.gtnhdash.mux;

import io.netty.channel.Channel;

/**
 * Installs the first-byte sniffer at the head of Minecraft's own child-channel pipeline.
 *
 * Called from a mixin on {@code net.minecraft.network.NetworkSystem$1#initChannel}, so the handler
 * sees raw bytes before the read-timeout / legacy-ping / splitter / decoder handlers.
 */
public final class HttpSniffer {

    private static volatile boolean enabled;
    private static volatile int httpPort;
    private static volatile String bindHost = "127.0.0.1";

    private HttpSniffer() {}

    public static void configure(boolean on, String host, int port) {
        bindHost = host == null || host.isEmpty() ? "127.0.0.1" : host;
        httpPort = port;
        enabled = on;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void install(Channel channel) {
        if (!enabled || channel == null) return;
        try {
            if (channel.pipeline()
                .get("gtnhdash-sniff") != null) return;
            channel.pipeline()
                .addFirst("gtnhdash-sniff", new HttpSniffHandler(bindHost, httpPort));
        } catch (Throwable ignored) {
            // A pipeline change must never break a player connection.
        }
    }
}
