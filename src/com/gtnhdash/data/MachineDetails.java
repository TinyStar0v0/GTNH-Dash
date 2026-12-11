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
                        it.put("name", stack.func_82833_r());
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
                                t.put(
                                    "fluid",
                                    fs.getFluid() == null ? "?"
                                        : fs.getFluid()
                                            .getName());
                            } catch (Throwable ignored) {}
                            fluids.add(t);
                        }
                    }
                }
            } catch (Throwable ignored) {}
            o.put("fluids", fluids);
        } catch (Throwable t) {
            o.put("error", String.valueOf(t.getMessage()));
        }
        return o;
    }
}
