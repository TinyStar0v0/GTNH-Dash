import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import com.gtnhdash.mux.PortMux;

/** Standalone check for PortMux: HTTP and Minecraft-style bytes on one port. */
public class MuxTest {

    public static void main(String[] args) throws Exception {
        startEcho(9901);
        startHttp(9902);
        Thread.sleep(200);

        PortMux mux = new PortMux(9900, 9901, 9902);
        if (!mux.start()) {
            System.out.println("FAIL start: " + mux.lastError());
            System.exit(1);
        }
        Thread.sleep(200);

        boolean okHttp = "HTTP-OK".equals(roundTrip("GET /api/health HTTP/1.1\r\nHost: x\r\n\r\n"));
        boolean okMc = "MC:4".equals(roundTrip("\u0010\u0000\u0002\u0000"));
        boolean okProxy = "HTTP-OK".equals(
            roundTrip("PROXY TCP4 1.2.3.4 5.6.7.8 111 222\r\nGET / HTTP/1.1\r\nHost: x\r\n\r\n"));

        System.out.println("http    = " + okHttp + " (http=" + mux.httpConnections() + ")");
        System.out.println("minecraft= " + okMc + " (mc=" + mux.mcConnections() + ")");
        System.out.println("proxyhdr = " + okProxy);
        mux.stop();
        System.exit(okHttp && okMc && okProxy ? 0 : 2);
    }

    private static String roundTrip(String payload) throws Exception {
        Socket socket = new Socket(InetAddress.getByName("127.0.0.1"), 9900);
        socket.setSoTimeout(3000);
        OutputStream out = socket.getOutputStream();
        out.write(payload.getBytes("ISO-8859-1"));
        out.flush();
        InputStream in = socket.getInputStream();
        byte[] buffer = new byte[256];
        int n = in.read(buffer);
        socket.close();
        return n <= 0 ? "" : new String(buffer, 0, n, "ISO-8859-1");
    }

    private static void startEcho(final int port) throws Exception {
        final ServerSocket server = new ServerSocket(port, 16, InetAddress.getByName("127.0.0.1"));
        Thread thread = new Thread(new Runnable() {

            @Override
            public void run() {
                while (true) {
                    try {
                        final Socket socket = server.accept();
                        Thread worker = new Thread(new Runnable() {

                            @Override
                            public void run() {
                                try {
                                    InputStream in = socket.getInputStream();
                                    byte[] buffer = new byte[256];
                                    int n = in.read(buffer);
                                    OutputStream out = socket.getOutputStream();
                                    out.write(("MC:" + n).getBytes("ISO-8859-1"));
                                    out.flush();
                                } catch (Exception ignored) {} finally {
                                    try {
                                        socket.close();
                                    } catch (Exception ignored) {}
                                }
                            }
                        });
                        worker.setDaemon(true);
                        worker.start();
                    } catch (Exception e) {
                        return;
                    }
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private static void startHttp(final int port) throws Exception {
        final ServerSocket server = new ServerSocket(port, 16, InetAddress.getByName("127.0.0.1"));
        Thread thread = new Thread(new Runnable() {

            @Override
            public void run() {
                while (true) {
                    try {
                        final Socket socket = server.accept();
                        Thread worker = new Thread(new Runnable() {

                            @Override
                            public void run() {
                                try {
                                    InputStream in = socket.getInputStream();
                                    byte[] buffer = new byte[256];
                                    in.read(buffer);
                                    OutputStream out = socket.getOutputStream();
                                    out.write("HTTP-OK".getBytes("ISO-8859-1"));
                                    out.flush();
                                } catch (Exception ignored) {} finally {
                                    try {
                                        socket.close();
                                    } catch (Exception ignored) {}
                                }
                            }
                        });
                        worker.setDaemon(true);
                        worker.start();
                    } catch (Exception e) {
                        return;
                    }
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }
}
