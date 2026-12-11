import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

import com.gtnhdash.mux.HttpSniffHandler;
import com.sun.net.httpserver.HttpServer;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;

/** End-to-end check of HttpSniffHandler with real Netty 4.0.10 (same version Minecraft uses). */
public class SniffTest {

    public static void main(String[] args) throws Exception {
        final StringBuilder seen = new StringBuilder();

        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 9998), 16);
        http.createContext("/", ex -> {
            synchronized (seen) {
                seen.setLength(0);
                seen.append("mux=")
                    .append(ex.getRequestHeaders()
                        .getFirst("X-GTNH-Mux"))
                    .append(" realIp=")
                    .append(ex.getRequestHeaders()
                        .getFirst("X-GTNH-Real-IP"));
            }
            byte[] body = "HTTP-OK".getBytes("UTF-8");
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody()
                .write(body);
            ex.close();
        });
        http.start();

        EventLoopGroup boss = new NioEventLoopGroup(1);
        EventLoopGroup worker = new NioEventLoopGroup(1);
        ServerBootstrap sb = new ServerBootstrap();
        sb.group(boss, worker)
            .channel(NioServerSocketChannel.class)
            .childHandler(new ChannelInitializer<Channel>() {

                @Override
                protected void initChannel(Channel ch) {
                    ch.pipeline()
                        .addFirst("sniff", new HttpSniffHandler("127.0.0.1", 9998));
                    ch.pipeline()
                        .addLast("mc", new ChannelInboundHandlerAdapter() {

                            @Override
                            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                                ByteBuf b = (ByteBuf) msg;
                                byte[] data = new byte[b.readableBytes()];
                                b.readBytes(data);
                                b.release();
                                ctx.writeAndFlush(Unpooled.wrappedBuffer(("MC-OK:" + data.length).getBytes()))
                                    .addListener(ChannelFutureListener.CLOSE);
                            }
                        });
                }
            });
        sb.bind(9999)
            .sync();

        String httpResp = send("GET / HTTP/1.1\r\nHost: x\r\n\r\n".getBytes("ISO-8859-1"));
        String mcResp = send(new byte[] { 0x10, 0x00, 0x02, 0x00 });

        boolean okHttp = httpResp.contains("HTTP-OK");
        boolean okMc = mcResp.startsWith("MC-OK");
        boolean okHeaders = seen.toString()
            .contains("mux=1") && seen.toString()
                .contains("realIp=127.0.0.1");

        System.out.println("http      = " + okHttp + "  [" + firstLine(httpResp) + "]");
        System.out.println("minecraft = " + okMc + "  [" + mcResp + "]");
        System.out.println("headers   = " + okHeaders + "  [" + seen + "]");

        http.stop(0);
        boss.shutdownGracefully();
        worker.shutdownGracefully();
        System.exit(okHttp && okMc && okHeaders ? 0 : 2);
    }

    private static String firstLine(String s) {
        int idx = s.indexOf("\r\n");
        return idx < 0 ? s : s.substring(0, idx);
    }

    private static String send(byte[] payload) throws Exception {
        Socket socket = new Socket("127.0.0.1", 9999);
        socket.setSoTimeout(4000);
        OutputStream out = socket.getOutputStream();
        out.write(payload);
        out.flush();
        InputStream in = socket.getInputStream();
        byte[] buffer = new byte[512];
        int n = in.read(buffer);
        socket.close();
        return n <= 0 ? "" : new String(buffer, 0, n, "ISO-8859-1");
    }
}
