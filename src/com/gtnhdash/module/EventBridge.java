package com.gtnhdash.module;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.ServerChatEvent;

/**
 * Single Forge listener owned by the panel. Modules never register on the event bus themselves,
 * so unloading a module can never leave a dead handler behind.
 */
public final class EventBridge {

    public EventBridge() {}

    @SubscribeEvent
    public void onChat(ServerChatEvent e) {
        try {
            ModuleHost.dispatchChat(e.player.func_70005_c_(), e.message);
        } catch (Throwable ignored) {}
    }

    @SubscribeEvent
    public void onCommand(CommandEvent e) {
        try {
            StringBuilder sb = new StringBuilder("/").append(e.command.func_71517_b());
            if (e.parameters != null) for (String p : e.parameters) sb.append(' ').append(p);
            ModuleHost.dispatchCommand(
                e.sender == null ? "?" : e.sender.func_70005_c_(),
                sb.toString());
        } catch (Throwable ignored) {}
    }
}
