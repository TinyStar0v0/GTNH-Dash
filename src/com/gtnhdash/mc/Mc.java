package com.gtnhdash.mc;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

/**
 * Thin SRG-named adapter for vanilla accessors.
 *
 * GTNH ships GregTech (and every other mod) compiled against SRG names, so this addon targets the
 * same names. Keeping them in one file means the rest of the codebase stays readable and the
 * compiler still proves every member exists against minecraft-1.7.10-srg.jar.
 */
public final class Mc {

    private Mc() {}

    // ---------------------------------------------------------------- server / world

    public static MinecraftServer server() {
        return MinecraftServer.func_71276_C();
    }

    public static List<?> players(MinecraftServer server) {
        if (server == null) return Collections.emptyList();
        return server.func_71203_ab().field_72404_b;
    }

    public static World[] worlds(MinecraftServer server) {
        if (server == null) return new World[0];
        return server.field_71305_c;
    }

    public static World world(MinecraftServer server, int dimension) {
        return server == null ? null : server.func_71218_a(dimension);
    }

    public static List<TileEntity> loadedTiles(World world) {
        @SuppressWarnings("unchecked")
        List<TileEntity> list = world.field_147482_g;
        return list;
    }

    public static TileEntity tile(World world, int x, int y, int z) {
        return world.func_147438_o(x, y, z);
    }

    public static int dim(World world) {
        return world.field_73011_w.field_76574_g;
    }

    public static String dimName(World world) {
        return world.field_73011_w.func_80007_l();
    }

    public static boolean remote(World world) {
        return world.field_72995_K;
    }

    public static long worldTime(World world) {
        return world.func_72820_D();
    }

    public static int x(TileEntity tile) {
        return tile.field_145851_c;
    }

    public static int y(TileEntity tile) {
        return tile.field_145848_d;
    }

    public static int z(TileEntity tile) {
        return tile.field_145849_e;
    }

    public static World tileWorld(TileEntity tile) {
        return tile.func_145831_w();
    }

    // ---------------------------------------------------------------- players

    public static String name(EntityPlayerMP player) {
        return player.func_70005_c_();
    }

    public static UUID uuid(EntityPlayerMP player) {
        return player.func_110124_au();
    }

    public static int dim(EntityPlayerMP player) {
        return player.field_71093_bK;
    }

    public static double posX(EntityPlayerMP player) {
        return player.field_70165_t;
    }

    public static double posY(EntityPlayerMP player) {
        return player.field_70163_u;
    }

    public static double posZ(EntityPlayerMP player) {
        return player.field_70161_v;
    }

    public static float health(EntityPlayerMP player) {
        return player.func_110143_aJ();
    }

    public static float maxHealth(EntityPlayerMP player) {
        return player.func_110138_aP();
    }

    public static int food(EntityPlayerMP player) {
        return player.func_71024_bL()
            .func_75116_a();
    }

    public static int armor(EntityPlayerMP player) {
        return player.func_70658_aO();
    }

    public static boolean flying(EntityPlayerMP player) {
        return player.field_71075_bZ.field_75100_b;
    }

    public static boolean creative(EntityPlayerMP player) {
        return player.field_71075_bZ.field_75098_d;
    }

    public static boolean op(EntityPlayerMP player) {
        return player.func_70003_b(2, "gtnhdash");
    }

    public static String gamemode(EntityPlayerMP player) {
        return player.field_71134_c.func_73081_b()
            .func_77149_b();
    }

    public static ItemStack[] mainInventory(EntityPlayerMP player) {
        return player.field_71071_by.field_70462_a;
    }

    public static ItemStack[] armorInventory(EntityPlayerMP player) {
        return player.field_71071_by.field_70460_b;
    }

    public static int selectedSlot(EntityPlayerMP player) {
        return player.field_71071_by.field_70461_c;
    }

    // ---------------------------------------------------------------- stacks

    public static Item item(ItemStack stack) {
        return stack.func_77973_b();
    }

    public static int count(ItemStack stack) {
        return stack.field_77994_a;
    }

    public static int damage(ItemStack stack) {
        return stack.func_77960_j();
    }

    public static int maxDamage(ItemStack stack) {
        return stack.func_77958_k();
    }

    public static String displayName(ItemStack stack) {
        return stack.func_82833_r();
    }

    public static boolean hasCustomName(ItemStack stack) {
        return stack.func_82837_s();
    }

    // ---------------------------------------------------------------- chat

    public static void message(ICommandSender sender, String text) {
        sender.func_145747_a(new ChatComponentText(text));
    }

    // ------------------------------------------------------------------ process / world stats

    public static long memUsedMB() {
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) >> 20;
    }

    public static long memMaxMB() {
        return Runtime.getRuntime()
            .maxMemory() >> 20;
    }

    /** Entity count per world; reflection keeps this working across SRG/MCP name sets. */
    public static int entities(World world) {
        Object list = field(world, "loadedEntityList", "field_72996_f");
        return list instanceof java.util.List ? ((java.util.List<?>) list).size() : -1;
    }

    public static int chunks(World world) {
        Object provider = call(world, "getChunkProvider", "func_72863_F");
        Object count = provider == null ? null : call(provider, "getLoadedChunkCount", "func_73152_e");
        return count instanceof Number ? ((Number) count).intValue() : -1;
    }

    private static Object field(Object target, String... names) {
        for (String name : names) {
            try {
                java.lang.reflect.Field f = target.getClass()
                    .getField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (Throwable ignored) {}
            try {
                java.lang.reflect.Field f = target.getClass()
                    .getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static Object call(Object target, String... names) {
        for (String name : names) {
            try {
                java.lang.reflect.Method m = target.getClass()
                    .getMethod(name);
                m.setAccessible(true);
                return m.invoke(target);
            } catch (Throwable ignored) {}
        }
        return null;
    }
}
