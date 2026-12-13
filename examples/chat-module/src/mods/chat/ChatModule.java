package mods.chat;

import com.gtnhdash.module.DashModule;
import cpw.mods.fml.common.FMLCommonHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class ChatModule implements DashModule {

    private static final int MAX = 200;

    private ModuleContext ctx;
    private final Deque<String> log = new ArrayDeque<String>();
    private boolean registered;

    public String id() { return "chat"; }
    public String name() { return "聊天广播"; }

    public NavPage page() {
        return new NavPage("chat", "\u804a\u5929",
            "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linejoin='round'><path d='M4 5.5h16v10H9l-5 4z'/><path d='M8 9.5h8M8 12.5h5'/></svg>");
    }

    public void init(ModuleContext c) {
        this.ctx = c;
        registered = true;
        c.route("console", (m, q, b) -> {
            if (!c.allowControl()) return "{\"error\":\"control disabled\"}";
            String cmd = param(q, "cmd");
            if (cmd.startsWith("/")) cmd = cmd.substring(1);
            return runConsole(cmd);
        });
        c.route("log", (m, q, b) -> dump());
        c.route("say", (m, q, b) -> {
            if (!c.allowControl()) return "{\"error\":\"control disabled\"}";
            String text = param(q, "text");
            try {
                net.minecraft.server.MinecraftServer s = FMLCommonHandler.instance().getMinecraftServerInstance();
                if (s == null) return "{\"error\":\"no server\"}";
                s.func_71203_ab().func_148539_a(new net.minecraft.util.ChatComponentText("\u00a7b[\u9762\u677f] \u00a7f" + text));
                push("out", "面板", text);
                return "{\"ok\":true}";
            } catch (Throwable t) {
                return "{\"error\":\"failed\"}";
            }
        });
    }

    @Override
    public void onChat(String player, String message) {
        push("chat", player, message);
    }

    @Override
    public void onCommand(String sender, String command) {
        push("cmd", sender, command);
    }

    public void dispose() {
        registered = false;
    }

    public void tick() {}

    public String status() { return registered ? "监听中" : "未注册"; }

    private synchronized void push(String kind, String who, String text) {
        if (text == null) return;
        long t = System.currentTimeMillis();
        String row = "{\"t\":" + t + ",\"kind\":\"" + kind + "\",\"who\":\"" + esc(who) + "\",\"text\":\"" + esc(text) + "\"}";
        log.addLast(row);
        while (log.size() > MAX) log.removeFirst();
    }

    private synchronized String dump() {
        StringBuilder sb = new StringBuilder("[");
        List<String> rows = new ArrayList<String>(log);
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(rows.get(i));
        }
        return sb.append(']').toString();
    }

    private static String param(String query, String key) {
        if (query == null) return "";
        for (String part : query.split("&")) {
            int i = part.indexOf('=');
            if (i > 0 && part.substring(0, i).equals(key)) {
                try {
                    return java.net.URLDecoder.decode(part.substring(i + 1), "UTF-8");
                } catch (Throwable t) {
                    return part.substring(i + 1);
                }
            }
        }
        return "";
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    /** Runs a command as the server console and captures its output. */
    private static String runConsole(final String command) {
        try {
            final net.minecraft.server.MinecraftServer server =
                FMLCommonHandler.instance().getMinecraftServerInstance();
            if (server == null) return "{\"error\":\"no server\"}";
            final StringBuilder out = new StringBuilder();
            net.minecraft.command.ICommandSender sender = new net.minecraft.command.ICommandSender() {

                public String func_70005_c_() { return "CONSOLE"; }

                public net.minecraft.util.IChatComponent func_145748_c_() {
                    return new net.minecraft.util.ChatComponentText("CONSOLE");
                }

                public void func_145747_a(net.minecraft.util.IChatComponent msg) {
                    out.append(msg.func_150260_c()).append('\n');
                }

                public boolean func_70003_b(int level, String cmd) { return true; }

                public net.minecraft.util.ChunkCoordinates func_82114_b() {
                    return new net.minecraft.util.ChunkCoordinates(0, 0, 0);
                }

                public net.minecraft.world.World func_130014_f_() { return server.func_130014_f_(); }
            };
            server.func_71187_D().func_71556_a(sender, command);
            String s = out.toString();
            return "{\"ok\":true,\"out\":\"" + esc(s) + "\"}";
        } catch (Throwable t) {
            return "{\"error\":\"" + esc(String.valueOf(t.getMessage())) + "\"}";
        }
    }
}

