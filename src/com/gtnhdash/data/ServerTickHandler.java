package com.gtnhdash.data;

import net.minecraft.server.MinecraftServer;

import com.gtnhdash.DashConfig;
import com.gtnhdash.mc.Mc;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Drives snapshot rebuilds and the control queue from the server thread.
 * When {@code web.startInMainMenu} is enabled the client tick keeps the panel alive before a world
 * exists; once an integrated/dedicated server is up only the server tick drives it.
 */
public final class ServerTickHandler {

    private final DashboardState state;
    private final DashConfig cfg;

    public ServerTickHandler(DashboardState state, DashConfig cfg) {
        this.state = state;
        this.cfg = cfg;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = Mc.server();
        if (server == null) return;
        if (state.ticks() % 600L == 0L) com.gtnhdash.DashMod.LOG.debug("server tick driving snapshot ({} ticks)", Long.valueOf(state.ticks()));
        state.tick(server);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!cfg.startInMainMenu) return;
        if (Mc.server() != null) return; // a world took over; the server tick owns the snapshot
        if (state.ticks() == 0L) com.gtnhdash.DashMod.LOG.info("main-menu mode: client ticks are driving the dashboard");
        state.tick(null);
    }
}
