package com.gtnhdash.command;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;

import com.gtnhdash.DashMod;
import com.gtnhdash.mc.Mc;

/** /gtnhdash token | status | reload (OP level 2). SRG overrides because vanilla names are remapped. */
public class CommandDash extends CommandBase {

    @Override
    public String func_71517_b() {
        return "gtnhdash";
    }

    @Override
    public String func_71518_a(ICommandSender sender) {
        return "/gtnhdash <token|status|reload>";
    }

    @Override
    public int func_82362_a() {
        return 2;
    }

    @Override
    public void func_71515_b(ICommandSender sender, String[] args) {
        String sub = args.length == 0 ? "status" : args[0].toLowerCase();
        if ("token".equals(sub)) {
            Mc.message(sender, "Dashboard token: " + DashMod.config().token);
            Mc.message(
                sender,
                "Open http://" + DashMod.config().bindAddress
                    + ":"
                    + DashMod.config().port
                    + " and paste the token in Settings.");
        } else if ("status".equals(sub)) {
            boolean webUp = DashMod.web() != null && DashMod.web()
                .isRunning();
            Mc.message(
                sender,
                "web=" + (webUp ? "running" : "stopped")
                    + (webUp ? "" : (DashMod.webError().isEmpty() ? "" : " (" + DashMod.webError() + ")"))
                    + " bind="
                    + DashMod.config().bindAddress
                    + ":"
                    + DashMod.actualWebPort()
                    + " control="
                    + DashMod.config().allowControl
                    + " machines="
                    + (DashMod.state() == null ? 0 : DashMod.state()
                        .machineCount())
                    + " mux="
                    + muxState());
        } else if ("reload".equals(sub)) {
            Mc.message(sender, "Config is loaded at server start; restart the server to apply changes.");
        } else {
            Mc.message(sender, func_71518_a(sender));
        }
    }

    private static String muxState() {
        if (DashMod.config().muxNetty) {
            return "netty(" + DashMod.actualWebPort() + ")";
        }
        if (DashMod.mux() != null && DashMod.mux()
            .isRunning()) {
            return DashMod.config().muxListenPort + "->" + DashMod.config().muxBackendPort;
        }
        if (!DashMod.config().muxEnabled) return "disabled";
        String error = DashMod.muxError();
        return error == null || error.isEmpty() ? "failed" : "failed (" + error + ")";
    }

    @Override
    public List<?> func_71516_a(ICommandSender sender, String[] args) {
        if (args.length != 1) return null;
        List<String> opts = new ArrayList<String>();
        opts.add("token");
        opts.add("status");
        opts.add("reload");
        return func_71530_a(args, opts.toArray(new String[0]));
    }

    /** CommandBase's bridge method is not re-generated when compiled against SRG names. */
    @Override
    public int compareTo(Object other) {
        if (other == this) return 0;
        if (!(other instanceof CommandBase)) return 1;
        return func_71517_b().compareTo(((CommandBase) other).func_71517_b());
    }
}
