package com.gtnhdash.data;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

import com.gtnhdash.mc.Mc;
import com.gtnhdash.web.Json;

import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

/** Detail drawer payload: slots, tanks and energy for one machine. */
public final class MachineDetails {

    private MachineDetails() {}

    public static Json.Obj describe(MinecraftServer server, String id) {
        Json.Obj o = Json.obj();
        try {
            String[] parts = id.split(":");
            if (parts.length != 4) return o.put("error", "bad id");
            World world = Mc.world(server, Integer.parseInt(parts[0]));
            TileEntity te = Mc.tile(world, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                Integer.parseInt(parts[3]));
            if (!(te instanceof IGregTechTileEntity)) return o.put("error", "not a machine");
            IGregTechTileEntity gt = (IGregTechTileEntity) te;
            IMetaTileEntity mte = gt.getMetaTileEntity();
            o.put("id", id);
            o.put("energy", gt.getStoredEU());
            o.put("capacity", gt.getEUCapacity());
            o.put("working", gt.isActive());
            o.put("allowed", gt.isAllowedToWork());

            Json.Arr items = Json.arr();
            try {
                if (mte instanceof IInventory) {
                    IInventory inv = (IInventory) mte;
                    int size = Math.min(128, inv.func_70302_i_());
                    for (int i = 0; i < size; i++) {
                        ItemStack stack = inv.func_70301_a(i);
                        if (stack == null) continue;
                        Json.Obj it = Json.obj();
                        it.put("slot", i);
                        it.put("name", Lang.display(stack.func_82833_r()));
                        it.put("count", stack.field_77994_a);
                        it.put("meta", stack.func_77960_j());
                        items.add(it);
                        if (items.size() >= 48) break;
                    }
                }
            } catch (Throwable ignored) {}
            o.put("items", items);

            Json.Arr fluids = Json.arr();
            try {
                if (mte instanceof IFluidHandler) {
                    FluidTankInfo[] tanks = ((IFluidHandler) mte).getTankInfo(ForgeDirection.UNKNOWN);
                    if (tanks != null) {
                        for (int i = 0; i < tanks.length && i < 12; i++) {
                            FluidTankInfo info = tanks[i];
                            if (info == null || info.fluid == null) continue;
                            FluidStack fs = info.fluid;
                            Json.Obj t = Json.obj();
                            t.put("tank", i);
                            t.put("amount", fs.amount);
                            t.put("capacity", info.capacity);
                            try {
                                String fn = "?";
                                try {
                                    fn = fs.getFluid() == null ? "?" : fs.getFluid().getLocalizedName(fs);
                                } catch (Throwable ignored) {}
                                t.put("fluid", Lang.display(fn));
                            } catch (Throwable ignored) {}
                            fluids.add(t);
                        }
                    }
                }
            } catch (Throwable ignored) {}
            // multiblock hatches: input/output buses, fluid and energy hatches
        if (mte instanceof gregtech.api.metatileentity.implementations.MTEMultiBlockBase) {
            gregtech.api.metatileentity.implementations.MTEMultiBlockBase mb =
                (gregtech.api.metatileentity.implementations.MTEMultiBlockBase) mte;
            com.gtnhdash.web.Json.Arr hatchList = new com.gtnhdash.web.Json.Arr();
            addHatchGroup(hatchList, mb.mInputBusses, "\u8f93\u5165\u603b\u7ebf");
            addHatchGroup(hatchList, mb.mOutputBusses, "\u8f93\u51fa\u603b\u7ebf");
            addHatchGroup(hatchList, mb.mInputHatches, "\u8f93\u5165\u4ed3");
            addHatchGroup(hatchList, mb.mOutputHatches, "\u8f93\u51fa\u4ed3");
            addHatchGroup(hatchList, mb.mEnergyHatches, "\u80fd\u6e90\u4ed3");
            addHatchGroup(hatchList, mb.mDynamoHatches, "\u52a8\u529b\u4ed3");
            addHatchGroup(hatchList, mb.mMaintenanceHatches, "\u7ef4\u62a4\u4ed3");
            addHatchGroup(hatchList, mb.mMufflerHatches, "\u6d88\u58f0\u4ed3");
            scanHatchFields(mte, hatchList);
            o.put("hatches", hatchList);
        }
        o.put("fluids", fluids);
        } catch (Throwable t) {
            o.put("error", String.valueOf(t.getMessage()));
        }
        return o;
    }

    private static void addHatchGroup(com.gtnhdash.web.Json.Arr list, java.util.List<?> hatches, String kind) {
        if (hatches == null) return;
        for (Object h : hatches) {
            if (!(h instanceof gregtech.api.interfaces.tileentity.IGregTechTileEntity)) continue;
            gregtech.api.interfaces.tileentity.IGregTechTileEntity g =
                (gregtech.api.interfaces.tileentity.IGregTechTileEntity) h;
            list.add(
                com.gtnhdash.web.Json.obj()
                    .put("kind", kind)
                    .put("x", g.getXCoord())
                    .put("y", g.getYCoord())
                    .put("z", g.getZCoord())
                    .put("info", hatchInfo(h)));
        }
    }

    private static String hatchInfo(Object h) {
        try {
            StringBuilder sb = new StringBuilder();
            if (h instanceof net.minecraft.inventory.IInventory) {
                net.minecraft.inventory.IInventory inv = (net.minecraft.inventory.IInventory) h;
                int types = 0, total = 0;
                for (int i = 0; i < inv.func_70302_i_(); i++) {
                    net.minecraft.item.ItemStack s = inv.func_70301_a(i);
                    if (s == null) continue;
                    types++;
                    total += s.field_77994_a;
                }
                if (types > 0) sb.append(types).append(" \u79cd \u00b7 ").append(total).append(" \u4ef6");
            }
            if (h instanceof net.minecraftforge.fluids.IFluidHandler) {
                net.minecraftforge.fluids.FluidTankInfo[] tanks =
                    ((net.minecraftforge.fluids.IFluidHandler) h)
                        .getTankInfo(net.minecraftforge.common.util.ForgeDirection.UNKNOWN);
                if (tanks != null) {
                    long amount = 0;
                    for (net.minecraftforge.fluids.FluidTankInfo tk : tanks) {
                        if (tk != null && tk.fluid != null) amount += tk.fluid.amount;
                    }
                    if (amount > 0) {
                        if (sb.length() > 0) sb.append(" \u00b7 ");
                        sb.append(amount).append(" L");
                    }
                }
            }
            return sb.toString();
        } catch (Throwable ignored) {}
        return "";
    }

    private static void addHatchList(com.gtnhdash.web.Json.Arr list, java.util.List<?> hatches, String kind,
        java.util.Set<Object> seen) {
        if (hatches == null) return;
        for (Object h : hatches) {
            if (!(h instanceof gregtech.api.interfaces.tileentity.IGregTechTileEntity)) continue;
            if (!seen.add(h)) continue;
            gregtech.api.interfaces.tileentity.IGregTechTileEntity g =
                (gregtech.api.interfaces.tileentity.IGregTechTileEntity) h;
            list.add(
                com.gtnhdash.web.Json.obj()
                    .put("kind", kind)
                    .put("x", g.getXCoord())
                    .put("y", g.getYCoord())
                    .put("z", g.getZCoord())
                    .put("info", hatchInfo(h)));
        }
    }

    /** Every List field of the machine that holds hatches, including addon (GT++ steam) ones. */
    private static void scanHatchFields(Object mte, com.gtnhdash.web.Json.Arr list) {
        java.util.Set<Object> seen = java.util.Collections.newSetFromMap(
            new java.util.IdentityHashMap<Object, Boolean>());
        for (Class<?> c = mte.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                if (!java.util.List.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(mte);
                    if (v instanceof java.util.List) {
                        addHatchList(list, (java.util.List<?>) v, kindOf(f.getName()), seen);
                    }
                } catch (Throwable ignored) {}
            }
        }
    }

    private static String kindOf(String field) {
        String n = field.toLowerCase();
        String p;
        if (n.contains("inputbus")) p = "\u8f93\u5165\u603b\u7ebf";
        else if (n.contains("outputbus")) p = "\u8f93\u51fa\u603b\u7ebf";
        else if (n.contains("input")) p = "\u8f93\u5165\u4ed3";
        else if (n.contains("output")) p = "\u8f93\u51fa\u4ed3";
        else if (n.contains("energy")) p = "\u80fd\u6e90\u4ed3";
        else if (n.contains("dynamo")) p = "\u52a8\u529b\u4ed3";
        else if (n.contains("maint")) p = "\u7ef4\u62a4\u4ed3";
        else if (n.contains("muffler")) p = "\u6d88\u58f0\u4ed3";
        else p = "\u4ed3";
        if (n.contains("steam")) p = p + "\uff08\u84b8\u6c7d\uff09";
        return p;
    }
}


