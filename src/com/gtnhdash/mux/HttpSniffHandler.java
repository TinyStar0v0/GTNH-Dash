package com.gtnhdash.mux;

import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.socket.nio.NioSocketChannel;

/**
 * Sits at the head of Minecraft's pipeline and decides once per connection:
 * HTTP (dashboard) or the Minecraft handshake (pass through untouched).
 *
 * HTTP connections are relayed byte-for-byte to the panel's loopback HTTP port, with the real
 * client address injected as headers so the panel's auth does not see 127.0.0.1.
 */
public final class HttpSniffHandler extends ChannelInboundHandlerAdapter {

    private static final Charset ASCII = Charset.forName("ISO-8859-1");
    private static final int MAX_HEAD = 2048;

    private final String httpHost;
    private final int httpPort;

    private ByteBuf pending = Unpooled.buffer(256);
    private int state; // 0 = sniffing, 1 = minecraft, 2 = http
    private boolean relayStarted;

    public HttpSniffHandler(String httpHost, int httpPort) {
        this.httpHost = httpHost;
        this.httpPort = httpPort;
    }

    @Override
    public void channelRead(final ChannelHandlerContext ctx, Object msg) {
        if (state == 1) {
            ctx.fireChannelRead(msg);
            return;
        }
        if (state == 2) {
            ctx.fireChannelRead(msg); // should not happen: handler removed after relay start
            return;
        }
        ByteBuf in = (ByteBuf) msg;
        try {
            pending = Unpooled.wrappedBuffer(pending, in.retain());
            int readable = pending.readableBytes();
            int verdict = decide(pending, readable);
            if (verdict == 0) return; // need more bytes
            if (verdict < 0) {
                state = 1;
                ByteBuf buffered = pending;
                pending = Unpooled.buffer(0);
                ctx.fireChannelRead(buffered);
                ctx.pipeline()
                    .remove(this);
                return;
            }
            if (readable > MAX_HEAD) {
                state = 1;
                ByteBuf buffered = pending;
                pending = Unpooled.buffer(0);
                ctx.fireChannelRead(buffered);
                ctx.pipeline()
                    .remove(this);
                return;
            }
            startRelay(ctx);
        } finally {
            in.release();
        }
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        if (state != 1 && pending.refCnt() > 0) pending.release();
    }

    /** 1 = HTTP, -1 = Minecraft, 0 = undecided. */
    private static int decide(ByteBuf buffer, int readable) {
        if (readable < 1) return 0;
        byte first = buffer.getByte(buffer.readerIndex());
        char c = (char) (first & 0xFF);
        if ("GPHDOTC".indexOf(c) < 0) return -1; // Minecraft starts with a small varint length
        int start = buffer.readerIndex();
        int len = Math.min(readable, 8);
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append((char) (buffer.getByte(start + i) & 0xFF));
        String prefix = sb.toString();
        if (prefix.startsWith("GET ") || prefix.startsWith("POST ") || prefix.startsWith("HEAD ")
            || prefix.startsWith("PUT ") || prefix.startsWith("DELETE ") || prefix.startsWith("OPTIONS ")
            || prefix.startsWith("PATCH ") || prefix.startsWith("CONNECT ") || prefix.startsWith("TRACE ")) {
            return 1;
        }
        if (len < 8) {
            // Short prefix: only stay undecided while it is still a valid method prefix.
            String[] verbs = { "GET ", "POST ", "HEAD ", "PUT ", "DELETE ", "OPTIONS ", "PATCH ", "CONNECT ",
                "TRACE " };
            for (String verb : verbs) {
                if (verb.startsWith(prefix)) return 0;
            }
            return -1;
        }
        return -1;
    }

    private void startRelay(final ChannelHandlerContext ctx) {
        if (relayStarted) return;
        relayStarted = true;
        state = 2;

        final Channel target;
        final ChannelFuture connect;
        try {
            final Bootstrap bootstrap = new Bootstrap();
            bootstrap.group(ctx.channel()
                .eventLoop())
                .channel(NioSocketChannel.class)
                .option(ChannelOption.TCP_NODELAY, Boolean.TRUE)
                .handler(new ChannelInitializer<Channel>() {

                    @Override
                    protected void initChannel(Channel ch) {
                        ch.pipeline()
                            .addLast("gtnhdash-back", new BackHandler(ctx.channel()));
                    }
                });
            connect = bootstrap.connect(new InetSocketAddress(httpHost, httpPort));
            target = connect.channel();
        } catch (Throwable t) {
            close(ctx.channel());
            return;
        }

        final Channel client = ctx.channel();
        connect.addListener(new ChannelFutureListener() {

            @Override
            public void operationComplete(ChannelFuture future) {
                if (!future.isSuccess()) {
                    close(client);
                    return;
                }
                try {
                    // Drop Minecraft's handlers by their well-known names (timeout, legacy_query,
                    // splitter, decoder, prepender, encoder, packet_handler). Removing by name from
                    // names() is unsafe: Netty 4.0 also lists the synthetic head/tail handlers.
                    for (String name : new String[] { "timeout", "legacy_query", "splitter", "decoder", "prepender",
                        "encoder", "packet_handler" }) {
                        if (client.pipeline()
                            .get(name) != null) {
                            client.pipeline()
                                .remove(name);
                        }
                    }
                    client.pipeline()
                        .addLast("gtnhdash-relay", new RelayHandler(target));
                    writeHttp(ctx, client, target);
                    if (client.pipeline()
                        .get("gtnhdash-sniff") != null) {
                        client.pipeline()
                            .remove("gtnhdash-sniff");
                    }
                    state = 2;
                } catch (Throwable t) {
                    close(client);
                    close(target);
                }
            }
        });
    }

    private void writeHttp(ChannelHandlerContext ctx, Channel client, Channel target) {
        ByteBuf buffered = pending;
        pending = Unpooled.buffer(0);
        ByteBuf out = Unpooled.buffer(buffered.readableBytes() + 128);
        int idx = indexOfCrlf(buffered);
        String realIp = "0.0.0.0";
        try {
            java.net.SocketAddress remote = client.remoteAddress();
            if (remote instanceof InetSocketAddress) {
                realIp = ((InetSocketAddress) remote).getAddress()
                    .getHostAddress();
            }
        } catch (Throwable ignored) {}
        if (idx < 0) {
            out.writeBytes(buffered);
        } else {
            int lineEnd = idx + 2;
            out.writeBytes(buffered, buffered.readerIndex(), lineEnd - buffered.readerIndex());
            String headers = "X-GTNH-Mux: 1\r\nX-GTNH-Real-IP: " + realIp + "\r\n";
            out.writeBytes(headers.getBytes(ASCII));
            out.writeBytes(buffered, lineEnd, buffered.writerIndex() - lineEnd);
        }
        buffered.release();
        target.writeAndFlush(out);
    }

    private static int indexOfCrlf(ByteBuf buffer) {
        int start = buffer.readerIndex();
        int end = buffer.writerIndex();
        for (int i = start; i + 1 < end; i++) {
            if (buffer.getByte(i) == '\r' && buffer.getByte(i + 1) == '\n') return i;
        }
        return -1;
    }

    private static void close(Channel channel) {
        try {
            channel.close();
        } catch (Throwable ignored) {}
    }

    /** Forwards inbound bytes from our channel to the panel HTTP connection. */
    private static final class RelayHandler extends ChannelInboundHandlerAdapter {

        private final Channel target;

        RelayHandler(Channel target) {
            this.target = target;
        }

        @Override
        public void channelRead(final ChannelHandlerContext ctx, Object msg) {
            if (target.isActive()) {
                target.writeAndFlush(msg);
            } else {
                ((ByteBuf) msg).release();
                ctx.close();
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            close(target);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            close(ctx.channel());
            close(target);
        }
    }

    /** Forwards the panel's response back to the browser and closes both sides correctly. */
    private static final class BackHandler extends ChannelInboundHandlerAdapter {

        private final Channel client;

        BackHandler(Channel client) {
            this.client = client;
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            if (client.isActive()) {
                client.writeAndFlush(msg);
            } else {
                ((ByteBuf) msg).release();
                ctx.close();
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            close(client);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            close(ctx.channel());
            close(client);
        }
    }
}
