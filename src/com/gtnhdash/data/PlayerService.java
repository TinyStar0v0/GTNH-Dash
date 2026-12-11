package com.gtnhdash.data;

import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;

import com.gtnhdash.mc.Mc;
import com.gtnhdash.web.Json;

import cpw.mods.fml.common.registry.GameRegistry;

/** Online player projection: status, position, gamemode, and (optionally) inventory contents. */
public final class PlayerService {

    private PlayerService() {}

    public static List<?> online(MinecraftServer server) {
        try {
            return Mc.players(server);
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    public static Json.Arr players(MinecraftServer server, boolean withInventory) {
        Json.Arr arr = Json.arr();
        for (Object o : online(server)) {
            if (!(o instanceof EntityPlayerMP)) continue;
            arr.add(player((EntityPlayerMP) o, withInventory));
        }
        return arr;
    }

    public static Json.Obj player(EntityPlayerMP p, boolean withInventory) {
        Json.Obj o = Json.obj();
        o.put("uuid", String.valueOf(Mc.uuid(p)));
        o.put("name", Mc.name(p));
        o.put("dim", Mc.dim(p));
        o.put("x", round(Mc.posX(p)));
        o.put("y", round(Mc.posY(p)));
        o.put("z", round(Mc.posZ(p)));
        o.put("health", round(Mc.health(p)));
        o.put("maxHealth", round(Mc.maxHealth(p)));
        o.put("food", Mc.food(p));
        o.put("armor", Mc.armor(p));
        o.put("flying", Mc.flying(p));
        o.put("creative", Mc.creative(p));
        o.put("op", Mc.op(p));
        try {
            o.put("gamemode", Mc.gamemode(p));
        } catch (Throwable t) {
            o.put("gamemode", "?");
        }
        if (withInventory) {
            o.put("inventory", inventory(p));
        }
        return o;
    }

    public static Json.Obj inventory(EntityPlayerMP p) {
        Json.Obj inv = Json.obj();
        inv.put("main", stacks(Mc.mainInventory(p)));
        inv.put("armor", stacks(Mc.armorInventory(p)));
        inv.put("selected", Mc.selectedSlot(p));
        return inv;
    }

    private static Json.Arr stacks(ItemStack[] items) {
        Json.Arr arr = Json.arr();
        if (items == null) return arr;
        for (ItemStack item : items) {
            arr.add(stack(item));
        }
        return arr;
    }

    private static Json.Obj stack(ItemStack s) {
        Json.Obj o = Json.obj();
        if (s == null || Mc.item(s) == null) {
            o.putNull("id");
            return o;
        }
        String id = "";
        try {
            GameRegistry.UniqueIdentifier uid = GameRegistry.findUniqueIdentifierFor(Mc.item(s));
            if (uid != null) id = uid.modId + ":" + uid.name;
        } catch (Throwable ignored) {}
        if (id.isEmpty()) {
            try {
                id = String.valueOf(Mc.item(s));
            } catch (Throwable ignored) {
                id = "unknown";
            }
        }
        o.put("id", id);
        String name;
        try {
            name = Mc.displayName(s);
        } catch (Throwable t) {
            name = id;
        }
        o.put("name", name);
        o.put("count", Mc.count(s));
        o.put("damage", Mc.damage(s));
        o.put("maxDamage", Math.max(0, Mc.maxDamage(s)));
        try {
            o.put("custom", Mc.hasCustomName(s));
        } catch (Throwable t) {
            o.put("custom", false);
        }
        return o;
    }

    private static double round(double v) {
        return Math.round(v * 100d) / 100d;
    }
}
