package com.gtnhdash.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.gtnhdash.DashMod;
import com.gtnhdash.mc.Mc;

import gregtech.api.enums.GTValues;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

/**
 * Scans loaded GT machines and exposes start/stop through the same switch the soft mallet uses:
 * {@link BaseMetaTileEntity#enableWorking()} / {@link BaseMetaTileEntity#disableWorking()}.
 * Server main thread only.
 */
public final class MachineService {

    private MachineService() {}

    /** "—", "-", "?" and other junk that some lang entries contain. */
    private static boolean isPlaceholder(String s) {
        if (s == null) return true;
        String v = s.trim();
        if (v.isEmpty() || v.length() <= 1) return true;
        return v.matches("[\\-\u2014\u2013_?]+");
    }

    public static List<MachineView> scan(MinecraftServer server, int limit) {
        List<MachineView> out = new ArrayList<MachineView>();
        World[] worlds = Mc.worlds(server);
        for (World world : worlds) {
            if (world == null) continue;
            List<TileEntity> tiles;
            try {
                tiles = new ArrayList<TileEntity>(Mc.loadedTiles(world));
            } catch (Throwable t) {
                continue;
            }
            for (TileEntity te : tiles) {
                if (out.size() >= limit) return out;
                if (!(te instanceof IGregTechTileEntity)) continue;
                IGregTechTileEntity gt = (IGregTechTileEntity) te;
                IMetaTileEntity imte;
                try {
                    imte = gt.getMetaTileEntity();
                } catch (Throwable t) {
                    continue;
                }
                if (!(imte instanceof MetaTileEntity)) continue;
                if (isInfrastructure(imte)) continue;
                try {
                    MachineView v = read(gt, te, world);
                    if (v != null) out.add(v);
                } catch (Throwable t) {
                    // A single misbehaving machine must never break the whole snapshot.
                    DashMod.LOG.debug("skip machine at " + Mc.x(te) + "," + Mc.y(te) + "," + Mc.z(te), t);
                }
            }
        }
        return out;
    }

    /**
     * Hatches, buses, cables, pipes, transformers and covers are parts, not machines.
     * Everything else GT registers (steam machines included) shows up in the panel.
     */
    /**
     * Parts, not machines: hatches/buses/hulls/casings/pipes/cables/transformers..., including the
     * differently-named ones added by GT++ / GTNH ("GT_MetaTileEntity_Hatch_*", "MTEHumongous*",
     * "MTECasing*", ...). Matching is substring-based on the full class name so naming style does
     * not matter.
     */
    private static boolean isInfrastructure(IMetaTileEntity mte) {
        String full = mte.getClass()
            .getName()
            .toLowerCase();
        String[] parts = { "hatch", "hull", "casing", "bus", "pipe", "cable", "transformer", "connector", "dynamo",
            "muffler", "maintenance", "cabletier", "wirelessenergy", "energyhatch" };
        for (String part : parts) {
            if (full.contains(part)) return true;
        }
        String extra = com.gtnhdash.DashMod.config().machineBlacklist;
        if (extra != null && !extra.trim().isEmpty()) {
            for (String part : extra.split(",")) {
                String p = part.trim()
                    .toLowerCase();
                if (!p.isEmpty() && full.contains(p)) return true;
            }
        }
        return false;
    }
    /** Which GTNH addon a machine class comes from, based on the jar it was loaded from. */
    public static String modTag(IMetaTileEntity mte) {
        try {
            java.security.CodeSource cs = mte.getClass().getProtectionDomain().getCodeSource();
            if (cs == null || cs.getLocation() == null) return "";
            String jar = cs.getLocation().toString().toLowerCase();
            if (jar.contains("gtsr")) return "gtsr";
            if (jar.contains("sciencenotleisure")) return "gtnl";
            if (jar.contains("twistspace") || jar.contains("gtnhcommunitymod")) return "tst";
            if (jar.contains("gregtech")) return "gt";
        } catch (Throwable ignored) {}
        return "";
    }
    private static MachineView read(IGregTechTileEntity gt, TileEntity te, World world) {
        IMetaTileEntity imte = gt.getMetaTileEntity();
        if (!(imte instanceof MetaTileEntity)) return null;
        MetaTileEntity mte = (MetaTileEntity) imte;

        MachineView v = new MachineView();
        v.dim = Mc.dim(world);
        v.x = Mc.x(te);
        v.y = Mc.y(te);
        v.z = Mc.z(te);
        v.name = safeName(mte);
        String key = null;
        try {
            key = mte.getLocalNameKey();
        } catch (Throwable ignored) {}
        v.nameZh = Lang.zh(key);
        if (isPlaceholder(v.nameZh)) v.nameZh = Lang.byEnglish(v.iconName);
        if (isPlaceholder(v.nameZh)) v.nameZh = v.name;
        if (isPlaceholder(v.nameZh)) v.nameZh = v.name;
        UUID owner = gt.getOwnerUuid();
        v.owner = owner == null ? "" : owner.toString();
        v.ownerName = gt.getOwnerName() == null ? "" : gt.getOwnerName();

        if (gt instanceof BaseMetaTileEntity) {
            BaseMetaTileEntity b = (BaseMetaTileEntity) gt;
            v.buffer = Math.max(0L, b.getStoredEU());
            v.capacity = Math.max(0L, b.getEUCapacity());
            v.enabled = b.isAllowedToWork();
            v.active = b.isActive();
            try {
                if (b.getLastShutDownReason() != null) {
                    v.shutdown = String.valueOf(
                        b.getLastShutDownReason()
                            .getDisplayString());
                    v.shutdownId = String.valueOf(
                        b.getLastShutDownReason()
                            .getID());
                }
            } catch (Throwable ignored) {}
        }

        if (imte instanceof MTEMultiBlockBase) {
            MTEMultiBlockBase m = (MTEMultiBlockBase) imte;
            v.kind = "multi";
            v.formed = m.mMachine;
            v.progress = m.getProgresstime();
            v.total = m.getMaxProgresstime();
            v.euT = m.mEUt;
            v.output = firstOutput(m.mOutputItems);
            v.voltage = m.getMaxInputVoltage();
            v.amps = m.getMaxInputAmps();
        } else if (imte instanceof MTEBasicMachine) {
            MTEBasicMachine m = (MTEBasicMachine) imte;
            v.kind = "single";
            v.formed = true;
            v.progress = m.getProgresstime();
            v.total = m.maxProgresstime();
            v.euT = m.mEUt;
            v.output = firstOutput(m.mOutputItems);
            v.voltage = m.maxEUInput();
            v.amps = m.maxAmperesIn();
        }
        v.tier = tierOf(v.voltage);
        // No EU input at all = steam (bronze machines, bricked blast furnace, steam multis).
        String lower = (v.name + " " + imte.getClass()
            .getSimpleName()).toLowerCase();
        v.mod = modTag(imte);
        try {
            if (gt instanceof gregtech.api.metatileentity.BaseMetaTileEntity) {
                v.gen = ((gregtech.api.metatileentity.BaseMetaTileEntity) gt).getAverageElectricOutput();
            }
        } catch (Throwable ignored) {}
        v.iconName = Lang.en(key);
        if (v.iconName == null || v.iconName.isEmpty()) v.iconName = v.name;
        v.category = v.voltage <= 0 || lower.contains("steam") || lower.contains("bronze") || lower.contains("boiler")
            ? "steam"
            : "electric";

        v.info = infoLines(mte);
        v.recipe = v.output.isEmpty() ? (v.info.isEmpty() ? "" : v.info.get(0)) : v.output;

        try {
            ItemStack form = mte.getStackForm(1);
            if (form != null && Mc.item(form) != null) {
                cpw.mods.fml.common.registry.GameRegistry.UniqueIdentifier uid = cpw.mods.fml.common.registry.GameRegistry
                    .findUniqueIdentifierFor(Mc.item(form));
                if (uid != null) v.iconItem = uid.modId + ":" + uid.name;
                v.iconMeta = Mc.damage(form);
            }
            v.iconKey = mte.getClass()
                .getSimpleName();
        } catch (Throwable ignored) {}

        if (!v.formed) v.status = "unformed";
        else if (!v.enabled) v.status = "stopped";
        else if (v.active) v.status = "running";
        else v.status = "idle";
        return v;
    }

    private static List<String> infoLines(MetaTileEntity mte) {
        try {
            String[] data = mte.getInfoData();
            if (data == null) return Collections.emptyList();
            List<String> lines = new ArrayList<String>(Math.min(6, data.length));
            for (String s : data) {
                if (s == null) continue;
                String clean = s.trim();
                if (clean.isEmpty()) continue;
                lines.add(clean);
                if (lines.size() >= 6) break;
            }
            return lines;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    private static String safeName(MetaTileEntity mte) {
        try {
            String n = mte.getLocalName();
            if (n != null && !n.isEmpty()) return n;
        } catch (Throwable ignored) {}
        try {
            return String.valueOf(mte.getLocalNameKey());
        } catch (Throwable ignored) {}
        return mte.getClass()
            .getSimpleName();
    }

    private static String firstOutput(ItemStack[] items) {        if (items == null) return "";
        for (ItemStack s : items) {
            if (s != null && Mc.item(s) != null) {
                try {
                    return Mc.displayName(s) + " x" + Mc.count(s);
                } catch (Throwable ignored) {
                    return "";
                }
            }
        }
        return "";
    }

    /** Index into {@link GTValues#V} for a voltage, 0 (ULV) when unknown. */
    public static int tierOf(long voltage) {
        if (voltage <= 0) return 0;
        int tier = 0;
        for (int i = 0; i < GTValues.V.length; i++) {
            if (voltage >= GTValues.V[i]) tier = i;
        }
        return tier;
    }

    public static String tierName(int tier) {
        if (tier < 0) return "?";
        if (tier < GTValues.VN.length) return GTValues.VN[tier];
        return "T" + tier;
    }

    /** @return "ok" on success, otherwise a short human readable reason. */
    public static String setWorking(MinecraftServer server, String id, boolean working) {
        int[] pos = parseId(id);
        if (pos == null) return "非法机器 ID";
        World world = Mc.world(server, pos[0]);
        if (world == null) return "维度 " + pos[0] + " 未加载";
        TileEntity te = Mc.tile(world, pos[1], pos[2], pos[3]);
        if (!(te instanceof BaseMetaTileEntity)) return "目标不是 GT 机器";
        BaseMetaTileEntity b = (BaseMetaTileEntity) te;
        try {
            if (working) b.enableWorking();
            else b.disableWorking();
            return b.isAllowedToWork() == working ? "ok" : "状态未切换";
        } catch (Throwable t) {
            return "控制失败: " + t.getClass()
                .getSimpleName();
        }
    }

    private static int[] parseId(String id) {
        if (id == null) return null;
        String[] parts = id.split(":");
        if (parts.length != 4) return null;
        try {
            return new int[] { Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                Integer.parseInt(parts[3]) };
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
