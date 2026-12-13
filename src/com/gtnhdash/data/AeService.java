package com.gtnhdash.data;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

import com.gtnhdash.DashMod;
import com.gtnhdash.web.Json;

import appeng.api.AEApi;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.pathing.IPathingGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.api.storage.IMEMonitor;

/** Watched AE2 networks: stored in config/gtnhdash-ae.properties, read on the server thread. */
public final class AeService {

    public static final class Net {

        public String id = "";
        public String label = "";
        public int dim;
        public int x, y, z;
    }

    private static final List<Net> NETS = new ArrayList<Net>();
    private static boolean loaded;

    private AeService() {}

    private static File file() {
        return new File(DashMod.config().file().getParentFile(), "gtnhdash-ae.properties");
    }

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        File f = file();
        if (!f.isFile()) return;
        Properties p = new Properties();
        try (Reader r = new InputStreamReader(new FileInputStream(f), "UTF-8")) {
            p.load(r);
        } catch (Throwable ignored) {
            return;
        }
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("net.")) continue;
            String[] v = p.getProperty(key, "").split(",");
            if (v.length < 4) continue;
            try {
                Net n = new Net();
                n.id = key.substring(4);
                n.dim = Integer.parseInt(v[0].trim());
                n.x = Integer.parseInt(v[1].trim());
                n.y = Integer.parseInt(v[2].trim());
                n.z = Integer.parseInt(v[3].trim());
                n.label = v.length > 4 ? v[4] : ("DIM " + n.dim);
                NETS.add(n);
            } catch (Throwable ignored) {}
        }
    }

    private static synchronized void save() {
        Properties p = new Properties();
        for (Net n : NETS) {
            p.setProperty("net." + n.id, n.dim + "," + n.x + "," + n.y + "," + n.z + "," + n.label);
        }
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file()), "UTF-8")) {
            p.store(w, "GTNH Dash AE networks");
        } catch (Throwable ignored) {}
    }

    public static synchronized List<Net> list() {
        ensureLoaded();
        return new ArrayList<Net>(NETS);
    }

    public static synchronized Net byId(String id) {
        ensureLoaded();
        for (Net n : NETS) if (n.id.equals(id)) return n;
        return null;
    }

    /** Adds a network; the block must be an AE grid host (controller, access point, interface...). */
    public static synchronized Json.Obj add(String label, int dim, int x, int y, int z) {
        ensureLoaded();
        Json.Obj o = Json.obj();
        if (!isGridHost(dim, x, y, z)) return o.put("error", "not-an-ae-block");
        Net n = new Net();
        n.id = "n" + System.currentTimeMillis();
        n.label = (label == null || label.trim().isEmpty()) ? ("DIM " + dim + " " + x + "," + y + "," + z) : label.trim();
        n.dim = dim;
        n.x = x;
        n.y = y;
        n.z = z;
        NETS.add(n);
        save();
        return o.put("ok", true)
            .put("id", n.id);
    }

    public static synchronized boolean remove(String id) {
        invalidate(id);
        ensureLoaded();
        for (int i = 0; i < NETS.size(); i++) {
            if (NETS.get(i).id.equals(id)) {
                NETS.remove(i);
                save();
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- grid access

    private static World world(int dim) {
        try {
            return DimensionManager.getWorld(dim);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Cheap check: the block is an AE grid host. Never forces a network path. */
    public static boolean isGridHost(int dim, int x, int y, int z) {
        World w = world(dim);
        if (w == null) return false;
        try {
            TileEntity te = w.func_147438_o(x, y, z);
            return te instanceof IGridHost;
        } catch (Throwable t) {
            return false;
        }
    }

    private static IGrid gridAt(int dim, int x, int y, int z) {
        World w = world(dim);
        if (w == null) return null;
        try {
            TileEntity te = w.func_147438_o(x, y, z);
            if (!(te instanceof IGridHost)) return null;
            IGridNode node = ((IGridHost) te).getGridNode(net.minecraftforge.common.util.ForgeDirection.UNKNOWN);
            if (node == null) node = ((IGridHost) te).getGridNode(net.minecraftforge.common.util.ForgeDirection.UP);
            return node == null ? null : node.getGrid();
        } catch (Throwable t) {
            return null;
        }
    }

    private static IGrid gridOf(Net n) {
        return gridAt(n.dim, n.x, n.y, n.z);
    }

    // ---------------------------------------------------------------- status

    private static final java.util.Map<String, Json.Obj> STATUS_CACHE = new java.util.HashMap<String, Json.Obj>();
    private static final java.util.Map<String, Long> STATUS_TIME = new java.util.HashMap<String, Long>();

    public static synchronized void invalidate(String id) {
        STATUS_CACHE.remove(id);
        STATUS_TIME.remove(id);
    }

    public static Json.Obj status(Net n) {
        Long at = STATUS_TIME.get(n.id);
        long now = System.currentTimeMillis();
        if (at != null && now - at.longValue() < 30000L) {
            Json.Obj cached = STATUS_CACHE.get(n.id);
            if (cached != null) return cached;
        }
        Json.Obj built = statusUncached(n);
        STATUS_CACHE.put(n.id, built);
        STATUS_TIME.put(n.id, Long.valueOf(now));
        return built;
    }

    private static Json.Obj statusUncached(Net n) {
        Json.Obj o = Json.obj();
        o.put("id", n.id);
        o.put("label", n.label);
        o.put("dim", n.dim);
        o.put("x", n.x)
            .put("y", n.y)
            .put("z", n.z);
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("online", false);
        o.put("online", true);
        try {
            IEnergyGrid e = grid.getCache(IEnergyGrid.class);
            if (e != null) {
                o.put("powerUsage", e.getAvgPowerUsage());
                o.put("powerInjection", e.getAvgPowerInjection());
                o.put("stored", e.getStoredPower());
                o.put("capacity", e.getMaxStoredPower());
                o.put("powered", e.isNetworkPowered());
            }
        } catch (Throwable ignored) {}
        try {
            IPathingGrid p = grid.getCache(IPathingGrid.class);
            if (p != null) {
                ControllerState cs = p.getControllerState();
                o.put("controller", cs == null ? "?" : cs.name());
                o.put("booting", p.isNetworkBooting());
            }
        } catch (Throwable ignored) {}
        try {
            ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
            o.put("cpus", cg == null ? 0 : cg.getCpus()
                .size());
            Json.Arr crafting = Json.arr();
            if (cg != null) {
                for (ICraftingCPU cpu : cg.getCpus()) {
                    Json.Obj c = Json.obj();
                    c.put("name", cpu.getName());
                    c.put("busy", cpu.isBusy());
                    c.put("storage", cpu.getAvailableStorage());
                    c.put("co", cpu.getCoProcessors());
                    try {
                        IAEItemStack out = cpu.getFinalOutput();
                        if (out != null && out.getItemStack() != null) {
                            c.put("output", itemName(out.getItemStack()));
                            c.put("remaining", cpu.getRemainingItemCount());
                            c.put("start", cpu.getStartItemCount());
                        }
                    } catch (Throwable ignored) {}
                    crafting.add(c);
                }
            }
            o.put("crafting", crafting);
        } catch (Throwable ignored) {}
        return o;
    }

    // ---------------------------------------------------------------- items

    private static Json.Obj itemsUncached(Net n, String query, String kind) {
        Json.Obj o = Json.obj();
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("error", "offline");
        String q = query == null ? "" : query.trim()
            .toLowerCase();
        boolean fluids = "fluid".equals(kind);
        Json.Arr arr = Json.arr();
        long total = 0;
        try {
            IStorageGrid sg = grid.getCache(IStorageGrid.class);
            if (sg == null) return o.put("error", "no-storage");
            if (fluids) {
                IMEMonitor<IAEFluidStack> inv = sg.getFluidInventory();
                IItemList<IAEFluidStack> list = inv.getAvailableItems(AEApi.instance()
                    .storage()
                    .createFluidList());
                for (IAEFluidStack s : list) {
                    if (s == null) continue;
                    String name = fluidName(s, n);
                    if (!q.isEmpty() && !name.toLowerCase()
                        .contains(q)) continue;
                    total++;
                    if (arr.size() >= 20000) continue;
                    arr.add(
                        Json.obj()
                            .put("name", name)
                            .put("count", s.getStackSize())
                            .put("key", "fluid:" + s.getFluid()
                                .getName()));
                }
            } else {
                IMEMonitor<IAEItemStack> inv = sg.getItemInventory();
                IItemList<IAEItemStack> list = inv.getAvailableItems(AEApi.instance()
                    .storage()
                    .createItemList());
                for (IAEItemStack s : list) {
                    if (s == null) continue;
                    ItemStack is = s.getItemStack();
                    if (is == null) continue;
                    String reg = registryName(is);
                    String key = reg + "@" + is.func_77960_j();
                    String raw = rawName(is);
                    String name = Lang.display(raw);
                    if (!q.isEmpty()) {
                        String lname = (name + " " + raw + " " + key).toLowerCase();
                        if (!lname.contains(q)) continue;
                    }
                    total++;
                    if (arr.size() >= 20000) continue;
                    arr.add(
                        Json.obj()
                            .put("name", name)
                            .put("nameEn", raw)
                            .put("item", reg)
                            .put("meta", is.func_77960_j())
                            .put("count", s.getStackSize())
                            .put("key", key)
                            .put("craftable", s.isCraftable()));
                }
            }
        } catch (Throwable t) {
            return o.put("error", "read-failed");
        }
        o.put("items", arr);
        o.put("total", total);
        o.put("kind", fluids ? "fluid" : "item");
        return o;
    }

    public static String itemKey(IAEItemStack s) {
        try {
            ItemStack is = s.getItemStack();
            if (is == null) return "?";
            return is.func_77973_b()
                .func_77658_a() + "@" + is.func_77960_j();
        } catch (Throwable t) {
            return "?";
        }
    }

    public static String itemName(ItemStack is) {
        try {
            return Lang.display(is.func_82833_r());
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String fluidName(IAEFluidStack s, Net n) {
        try {
            String raw = s.getFluid()
                .getLocalizedName(s.getFluidStack());
            return Lang.display(raw);
        } catch (Throwable t) {
            return "?";
        }
    }

    // ---------------------------------------------------------------- crafting (plan is computed by the caller on the server thread)

    /** Item stacks that have a pattern, with the pattern item name and outputs. */
    public static Json.Obj patterns(Net n, String query) {
        Json.Obj o = Json.obj();
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("error", "offline");
        ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
        if (cg == null) return o.put("error", "no-crafting");
        String q = query == null ? "" : query.trim()
            .toLowerCase();
        Json.Arr arr = Json.arr();
        try {
            for (java.util.Map.Entry<IAEItemStack, ?> en : cg.getCraftingPatterns()
                .entrySet()) {
                IAEItemStack out = en.getKey();
                if (out == null) continue;
                String name = itemName(out.getItemStack());
                if (!q.isEmpty() && !name.toLowerCase()
                    .contains(q)) continue;
                arr.add(
                    Json.obj()
                        .put("name", name)
                        .put("key", itemKey(out))
                        .put("outputs", out.getStackSize()));
                if (arr.size() >= 5000) break;
            }
        } catch (Throwable t) {
            return o.put("error", "pattern-failed");
        }
        o.put("patterns", arr);
        return o;
    }

    public static String ownerName() {
        try {
            String n = DashMod.config().defaultOwnerName;
            return (n == null || n.trim().isEmpty()) ? "TinyStar0v0" : n.trim();
        } catch (Throwable t) {
            return "TinyStar0v0";
        }
    }

    public static List<Net> snapshot() {
        return Collections.unmodifiableList(list());
    }

    /** "modid:name" for the icon endpoint (unlocalised names are not registry names). */
    private static String registryName(ItemStack is) {
        try {
            String id = (String) net.minecraft.item.Item.field_150901_e.func_148750_c(is.func_77973_b());
            return id == null ? "?" : id.toString();
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String rawName(ItemStack is) {
        try {
            return is.func_82833_r();
        } catch (Throwable t) {
            return "?";
        }
    }

    private static final java.util.Map<String, String> AE_LABELS = new java.util.HashMap<String, String>();
    static {
        AE_LABELS.put("TileController", "\u63a7\u5236\u5668");
        AE_LABELS.put("TileDrive", "\u9a71\u52a8\u5668");
        AE_LABELS.put("TileChest", "ME\u7bb1\u5b50");
        AE_LABELS.put("TileInterface", "ME\u63a5\u53e3");
        AE_LABELS.put("TileCable", "ME\u7ebf\u7f06");
        AE_LABELS.put("TileCraftingStorage", "\u5408\u6210\u5b58\u50a8");
        AE_LABELS.put("TileCraftingMonitor", "\u5408\u6210\u76d1\u89c6\u5668");
        AE_LABELS.put("TileCraftingAccelerator", "\u5408\u6210\u52a0\u901f\u5668");
        AE_LABELS.put("TileMultiBlock", "\u591a\u5757\u7ed3\u6784");
        AE_LABELS.put("TileMolecularAssembler", "\u5206\u5b50\u88c5\u914d\u5668");
        AE_LABELS.put("TileQNB", "\u91cf\u5b50\u7f51\u6865");
        AE_LABELS.put("TileEnergyAcceptor", "\u80fd\u6e90\u63a5\u6536\u5668");
        AE_LABELS.put("TileEnergyCell", "\u80fd\u6e90\u5143\u4ef6");
        AE_LABELS.put("TileWireless", "\u65e0\u7ebf\u63a5\u5165\u70b9");
        AE_LABELS.put("TileSecurity", "\u5b89\u5168\u7ec8\u7aef");
        AE_LABELS.put("TileIOPort", "IO\u7aef\u53e3");
        AE_LABELS.put("TilePatternProvider", "\u6837\u677f\u4f9b\u5e94\u5668");
        AE_LABELS.put("TileAssembler", "\u88c5\u914d\u5668");
    }

    private static String aeLabel(String cls) {
        String v = AE_LABELS.get(cls);
        return v == null ? cls : v;
    }

    /** Full detail: device list by type and crafting CPU count. Heavier than status(). */
    public static Json.Obj detail(Net n) {
        Json.Obj o = status(n);
        IGrid grid = gridOf(n);
        if (grid == null) return o;
        try {
            java.util.Map<String, Integer> counts = new java.util.TreeMap<String, Integer>();
            for (Class<? extends IGridHost> c : grid.getMachinesClasses()) {
                int size = grid.getMachines(c)
                    .size();
                String name = c.getName();
                int dot = name.lastIndexOf('.');
                if (dot > 0) name = name.substring(dot + 1);
                counts.put(name, Integer.valueOf(size));
            }
            Json.Arr devices = Json.arr();
            int total = 0;
            for (java.util.Map.Entry<String, Integer> en : counts.entrySet()) {
                total += en.getValue()
                    .intValue();
                devices.add(
                    Json.obj()
                        .put("name", aeLabel(en.getKey()))
                        .put("cls", en.getKey())
                        .put("count", en.getValue()
                            .intValue()));
            }
            o.put("devices", devices);
            o.put("deviceCount", total);
            ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
            o.put("cpus", cg == null ? 0 : cg.getCpus()
                .size());
        } catch (Throwable ignored) {}
        return o;
    }

    // ---------------------------------------------------------------- crafting

    private static final String[] NOOP = new String[0];

    private static BaseActionSource machineSource() {
        return new BaseActionSource() {

            @Override
            public boolean isPlayer() {
                return false;
            }

            @Override
            public boolean isMachine() {
                return true;
            }
        };
    }

    private static IAEItemStack stackFor(IGrid grid, String key, long amount) {
        try {
            IStorageGrid sg = grid.getCache(IStorageGrid.class);
            if (sg != null) {
                IItemList<IAEItemStack> list = sg.getItemInventory()
                    .getAvailableItems(AEApi.instance()
                        .storage()
                        .createItemList());
                for (IAEItemStack s : list) {
                    if (s != null && itemKey(s).equals(key)) {
                        IAEItemStack copy = s.copy();
                        copy.setStackSize(amount);
                        return copy;
                    }
                }
            }
        } catch (Throwable ignored) {}
        // not in the network: rebuild from the registry
        try {
            int at = key.lastIndexOf('@');
            String reg = at > 0 ? key.substring(0, at) : key;
            int meta = at > 0 ? Integer.parseInt(key.substring(at + 1)) : 0;
            net.minecraft.item.Item item = (net.minecraft.item.Item) net.minecraft.item.Item.field_150901_e
                .func_82594_a(reg);
            if (item == null) return null;
            IAEItemStack out = AEApi.instance()
                .storage()
                .createItemStack(new ItemStack(item, 1, meta));
            out.setStackSize(amount);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Plan: stock, CPU availability, pattern count and the required item list. */
    public static Json.Obj craftPlan(Net n, String key, long amount) {
        Json.Obj o = Json.obj();
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("error", "offline");
        ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
        if (cg == null) return o.put("error", "no-crafting");
        IAEItemStack target = stackFor(grid, key, Math.max(1L, Math.min(amount, 1000000L)));
        if (target == null) return o.put("error", "unknown-item");
        try {
            long stock = 0;
            IStorageGrid sg = grid.getCache(IStorageGrid.class);
            IItemList<IAEItemStack> all = sg.getItemInventory()
                .getAvailableItems(AEApi.instance()
                    .storage()
                    .createItemList());
            for (IAEItemStack s : all) if (s != null && itemKey(s).equals(key)) stock += s.getStackSize();
            o.put("stock", stock);
            o.put("craftable", cg.canEmitFor(target));
            o.put("requesting", cg.isRequesting(target));
            Json.Arr cpus = Json.arr();
            for (ICraftingCPU cpu : cg.getCpus()) {
                cpus.add(
                    Json.obj()
                        .put("name", cpu.getName())
                        .put("busy", cpu.isBusy())
                        .put("storage", cpu.getAvailableStorage())
                        .put("co", cpu.getCoProcessors()));
            }
            o.put("cpus", cpus);
            int patterns = 0;
            try {
                java.util.Map<IAEItemStack, ?> map = cg.getCraftingPatterns();
                for (IAEItemStack out : map.keySet()) {
                    if (out != null && itemKey(out).equals(key)) {
                        Object v = map.get(out);
                        if (v instanceof java.util.Collection) patterns += ((java.util.Collection<?>) v).size();
                    }
                }
            } catch (Throwable ignored) {}
            o.put("patterns", patterns);
            // simulate the job to learn the required items and CPU bytes
            java.util.concurrent.Future<ICraftingJob> future = cg.beginCraftingJob(
                world(n.dim),
                grid,
                machineSource(),
                target,
                null);
            ICraftingJob job = future.get(8, java.util.concurrent.TimeUnit.SECONDS);
            if (job != null) {
                o.put("bytes", job.getByteTotal());
                @SuppressWarnings("unchecked")
                IItemList<appeng.api.storage.data.IAEStack<?>> plan =
                    (IItemList<appeng.api.storage.data.IAEStack<?>>) (IItemList<?>) AEApi.instance()
                        .storage()
                        .createItemList();
                try {
                    job.populatePlan(plan);
                    Json.Arr needs = Json.arr();
                    int i = 0;
                    for (appeng.api.storage.data.IAEStack<?> s : plan) {
                        if (s == null) continue;
                        String nm = s instanceof IAEItemStack ? itemName(((IAEItemStack) s).getItemStack())
                            : String.valueOf(s);
                        needs.add(
                            Json.obj()
                                .put("name", nm)
                                .put("count", s.getStackSize()));
                        if (++i >= 40) break;
                    }
                    o.put("needs", needs);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            o.put("error", "plan-failed: " + t);
        }
        return o;
    }

    /** Submits the crafting job to the first free CPU. */
    public static Json.Obj order(Net n, String key, long amount) {
        Json.Obj o = Json.obj();
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("error", "offline");
        ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
        if (cg == null) return o.put("error", "no-crafting");
        IAEItemStack target = stackFor(grid, key, Math.max(1L, Math.min(amount, 1000000L)));
        if (target == null) return o.put("error", "unknown-item");
        try {
            ICraftingCPU cpu = null;
            for (ICraftingCPU c : cg.getCpus()) {
                if (!c.isBusy()) {
                    cpu = c;
                    break;
                }
            }
            if (cpu == null) return o.put("error", "no-cpu");
            java.util.concurrent.Future<ICraftingJob> future = cg.beginCraftingJob(
                world(n.dim),
                grid,
                machineSource(),
                target,
                null);
            ICraftingJob job = future.get(10, java.util.concurrent.TimeUnit.SECONDS);
            if (job == null) return o.put("error", "job-failed");
            ICraftingLink link = cg.submitJob(job, null, cpu, false, machineSource());
            if (link == null) return o.put("error", "submit-failed");
            return o.put("ok", true)
                .put("id", link.getCraftingID())
                .put("cpu", cpu.getName())
                .put("amount", amount);
        } catch (Throwable t) {
            return o.put("error", "order-failed: " + t);
        }
    }

    // ---------------------------------------------------------------- pattern providers

    /** Every pattern provider in the grid with the patterns it actually holds. */
    private static final java.util.Map<String, Json.Obj> PROV_CACHE = new java.util.HashMap<String, Json.Obj>();
    private static final java.util.Map<String, Long> PROV_TIME = new java.util.HashMap<String, Long>();

    public static synchronized void invalidateProviders(String id) {
        PROV_CACHE.remove(id);
        PROV_TIME.remove(id);
    }

    private static final class Scan {

        java.util.List<IGridNode> nodes = new java.util.ArrayList<IGridNode>();
        int idx;
        int processed;
        final java.util.Map<String, Object[]> agg = new java.util.LinkedHashMap<String, Object[]>();
    }

    private static final java.util.Map<String, Scan> SCANS = new java.util.HashMap<String, Scan>();

    /** Starts (or resumes) an incremental scan; the tick handler does the actual work. */
    public static Json.Obj providers(Net n, String query) {
        return providers(n, query, false);
    }

    public static Json.Obj providers(Net n, String query, boolean refresh) {
        synchronized (SCANS) {
            if (SCANS.containsKey(n.id)) {
                Scan s = SCANS.get(n.id);
                return Json.obj()
                    .put("scanning", true)
                    .put("done", s.processed)
                    .put("total", s.nodes.size());
            }
            Long at = PROV_TIME.get(n.id);
            Json.Obj cached = PROV_CACHE.get(n.id);
            if (!refresh && cached != null && at != null && System.currentTimeMillis() - at.longValue() < 300000L) {
                return cached;
            }
            IGrid grid = gridOf(n);
            if (grid == null) return Json.obj().put("error", "offline");
            Scan s = new Scan();
            try {
                for (Class<? extends IGridHost> c : grid.getMachinesClasses()) {
                    if (!appeng.api.networking.crafting.ICraftingProvider.class.isAssignableFrom(c)) continue;
                    for (IGridNode node : grid.getMachines(c)) s.nodes.add(node);
                }
            } catch (Throwable t) {
                return Json.obj().put("error", "scan-failed: " + t);
            }
            SCANS.put(n.id, s);
            return Json.obj()
                .put("scanning", true)
                .put("done", 0)
                .put("total", s.nodes.size());
        }
    }

    /** Server tick: processes a slice of every running scan. */
    public static void tick() {
        java.util.List<String> finished = null;
        synchronized (SCANS) {
            if (SCANS.isEmpty()) return;
            for (java.util.Map.Entry<String, Scan> en : new java.util.ArrayList<java.util.Map.Entry<String, Scan>>(
                SCANS.entrySet())) {
                final Scan s = en.getValue();
                int budget = 48;
                try {
                    budget = Math.max(4, DashMod.config().aeScanPerTick);
                } catch (Throwable ignored) {}
                while (budget-- > 0 && s.idx < s.nodes.size()) {
                    IGridNode node = s.nodes.get(s.idx++);
                    s.processed++;
                    IGridHost host = null;
                    try {
                        host = node.getMachine();
                    } catch (Throwable ignored) {}
                    if (!(host instanceof appeng.api.networking.crafting.ICraftingProvider)) continue;
                    try {
                        ((appeng.api.networking.crafting.ICraftingProvider) host).provideCrafting(
                            new appeng.api.networking.crafting.ICraftingProviderHelper() {

                                @Override
                                public void addCraftingOption(
                                    appeng.api.networking.crafting.ICraftingMedium medium,
                                    appeng.api.networking.crafting.ICraftingPatternDetails details) {
                                    if (details == null) return;
                                    try {
                                        IAEItemStack[] outs = details.getCondensedOutputs();
                                        if (outs == null || outs.length == 0 || outs[0] == null) return;
                                        String key = itemKey(outs[0]);
                                        Object[] row = s.agg.get(key);
                                        if (row == null) {
                                            s.agg.put(
                                                key,
                                                new Object[] { itemName(outs[0].getItemStack()), Integer.valueOf(1),
                                                    Long.valueOf(outs[0].getStackSize()) });
                                        } else {
                                            row[1] = Integer.valueOf(((Integer) row[1]).intValue() + 1);
                                        }
                                    } catch (Throwable ignored) {}
                                }

                                @Override
                                public void setEmitable(IAEItemStack stack) {}

                                @Override
                                public void setEmitable(appeng.api.storage.data.IAEStack<?> stack) {}
                            });
                    } catch (Throwable ignored) {}
                }
                if (s.idx >= s.nodes.size()) {
                    if (finished == null) finished = new java.util.ArrayList<String>();
                    finished.add(en.getKey());
                }
            }
            if (finished != null) {
                for (String id : finished) {
                    Scan s = SCANS.remove(id);
                    if (s == null) continue;
                    PROV_CACHE.put(id, buildProviderResult(s));
                    PROV_TIME.put(id, Long.valueOf(System.currentTimeMillis()));
                }
            }
        }
    }

    private static Json.Obj buildProviderResult(Scan s) {
        Json.Obj o = Json.obj();
        Json.Arr arr = Json.arr();
        int total = 0;
        for (java.util.Map.Entry<String, Object[]> en : s.agg.entrySet()) {
            Object[] v = en.getValue();
            total++;
            if (arr.size() >= 20000) continue;
            arr.add(
                Json.obj()
                    .put("key", en.getKey())
                    .put("name", (String) v[0])
                    .put("patterns", ((Integer) v[1]).intValue())
                    .put("per", ((Long) v[2]).longValue()));
        }
        o.put("craftable", arr);
        o.put("total", total);
        o.put("scanning", false);
        return o;
    }


    // ---------------------------------------------------------------- async planning

    private static final class Pending {

        java.util.concurrent.Future<ICraftingJob> future;
        String key;
        long amount;
        boolean order;
        Json.Obj result;
    }

    private static final java.util.Map<String, Pending> PENDING = new java.util.HashMap<String, Pending>();
    private static long tokenSeq;

    /** Starts a crafting-plan computation without blocking the server thread. */
    public static Json.Obj planStart(Net n, String key, long amount) {
        return startJob(n, key, amount, false);
    }

    public static Json.Obj orderStart(Net n, String key, long amount) {
        return startJob(n, key, amount, true);
    }

    private static synchronized Json.Obj startJob(Net n, String key, long amount, boolean order) {
        Json.Obj o = Json.obj();
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("error", "offline");
        ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
        if (cg == null) return o.put("error", "no-crafting");
        IAEItemStack target = stackFor(grid, key, Math.max(1L, Math.min(amount, 1000000L)));
        if (target == null) return o.put("error", "unknown-item");
        try {
            Pending p = new Pending();
            p.key = key;
            p.amount = amount;
            p.order = order;
            p.future = cg.beginCraftingJob(world(n.dim), grid, machineSource(), target, null);
            if (p.future == null) return o.put("error", "job-not-started");
            String token = "p" + (++tokenSeq);
            PENDING.put(token, p);
            return o.put("token", token);
        } catch (Throwable t) {
            return o.put("error", "job-start: " + shorten(t));
        }
    }

    /** Polls a pending plan; never blocks. */
    public static synchronized Json.Obj planPoll(Net n, String token) {
        Pending p = PENDING.get(token);
        if (p == null) return Json.obj().put("error", "unknown-token");
        if (!p.future.isDone()) return Json.obj().put("pending", true);
        PENDING.remove(token);
        Json.Obj o = Json.obj();
        try {
            ICraftingJob job = p.future.get();
            if (job == null) return o.put("error", "job-failed");
            IGrid grid = gridOf(n);
            long stock = 0;
            try {
                IStorageGrid sg = grid.getCache(IStorageGrid.class);
                IItemList<IAEItemStack> all = sg.getItemInventory()
                    .getAvailableItems(AEApi.instance()
                        .storage()
                        .createItemList());
                for (IAEItemStack s : all) if (s != null && itemKey(s).equals(p.key)) stock += s.getStackSize();
            } catch (Throwable ignored) {}
            o.put("ready", true);
            o.put("stock", stock);
            Json.Arr cpus = Json.arr();
            ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
            for (ICraftingCPU cpu : cg.getCpus()) {
                cpus.add(
                    Json.obj()
                        .put("name", cpu.getName())
                        .put("busy", cpu.isBusy())
                        .put("storage", cpu.getAvailableStorage())
                        .put("co", cpu.getCoProcessors()));
            }
            o.put("cpus", cpus);
            o.put("bytes", job.getByteTotal());
            java.util.Map<String, Long> stockByKey = new java.util.HashMap<String, Long>();
            try {
                IStorageGrid sg2 = grid.getCache(IStorageGrid.class);
                IItemList<IAEItemStack> all2 = sg2.getItemInventory()
                    .getAvailableItems(AEApi.instance()
                        .storage()
                        .createItemList());
                for (IAEItemStack s : all2) {
                    if (s == null) continue;
                    stockByKey.put(itemKey(s), Long.valueOf(s.getStackSize()));
                }
                try {
                    IMEMonitor<IAEFluidStack> finv = sg2.getFluidInventory();
                    IItemList<IAEFluidStack> fl = finv.getAvailableItems(AEApi.instance()
                        .storage()
                        .createFluidList());
                    for (IAEFluidStack s : fl) {
                        if (s == null) continue;
                        stockByKey.put("fluid:" + s.getFluid()
                            .getName(), Long.valueOf(s.getStackSize()));
                    }
                } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
            try {
                @SuppressWarnings("unchecked")
                IItemList<appeng.api.storage.data.IAEStack<?>> plan =
                    (IItemList<appeng.api.storage.data.IAEStack<?>>) (IItemList<?>) AEApi.instance()
                        .storage()
                        .createItemList();
                job.populatePlan(plan);
                Json.Arr needs = Json.arr();
                int i = 0;
                for (appeng.api.storage.data.IAEStack<?> s : plan) {
                    if (s == null) continue;
                    String nm = s instanceof IAEItemStack ? itemName(((IAEItemStack) s).getItemStack())
                        : String.valueOf(s);
                    String nkey;
                    if (s instanceof IAEItemStack) nkey = itemKey((IAEItemStack) s);
                    else if (s instanceof IAEFluidStack) nkey = "fluid:" + ((IAEFluidStack) s).getFluid()
                        .getName();
                    else nkey = "?";
                    Long have = stockByKey.get(nkey);
                    needs.add(
                        Json.obj()
                            .put("name", nm)
                            .put("count", s.getStackSize())
                            .put("key", nkey)
                            .put("stock", have == null ? 0L : have.longValue()));
                    if (++i >= 40) break;
                }
                o.put("needs", needs);
            } catch (Throwable ignored) {}
            return o;
        } catch (Throwable t) {
            return o.put("error", "plan-poll: " + shorten(t));
        }
    }



    /** Polls an order; submits to a free CPU when the job is ready. */
    public static synchronized Json.Obj orderPoll(Net n, String token) {
        Pending p = PENDING.get(token);
        if (p == null) return Json.obj().put("error", "unknown-token");
        if (!p.future.isDone()) return Json.obj().put("pending", true);
        PENDING.remove(token);
        try {
            ICraftingJob job = p.future.get();
            if (job == null) return Json.obj().put("error", "job-failed");
            IGrid grid = gridOf(n);
            ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
            ICraftingCPU cpu = null;
            for (ICraftingCPU c : cg.getCpus()) {
                if (!c.isBusy()) {
                    cpu = c;
                    break;
                }
            }
            if (cpu == null) return Json.obj().put("error", "no-cpu");
            ICraftingLink link = cg.submitJob(job, null, cpu, false, machineSource());
            if (link == null) return Json.obj().put("error", "submit-failed");
            try {
                LINKS.put(
                    link.getCraftingID(),
                    link);
                // snapshot the ingredient list so the task view can show it later
                try {
                    Json.Arr needs = Json.arr();
                    @SuppressWarnings("unchecked")
                    IItemList<appeng.api.storage.data.IAEStack<?>> plan =
                        (IItemList<appeng.api.storage.data.IAEStack<?>>) (IItemList<?>) AEApi.instance()
                            .storage()
                            .createItemList();
                    job.populatePlan(plan);
                    int needCount = 0;
                    for (appeng.api.storage.data.IAEStack<?> st : plan) {
                        if (st == null) continue;
                        String nm = st instanceof IAEItemStack ? itemName(((IAEItemStack) st).getItemStack())
                            : String.valueOf(st);
                        needs.add(
                            Json.obj()
                                .put("name", nm)
                                .put("count", st.getStackSize()));
                        if (++needCount >= 40) break;
                    }
                    TASK_NEEDS.put(link.getCraftingID(), needs);
                } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
            return Json.obj()
                .put("ok", true)
                .put("cpu", cpu.getName())
                .put("id", link.getCraftingID());
        } catch (Throwable t) {
            return Json.obj().put("error", "order-poll: " + shorten(t));
        }
    }

    private static String shorten(Throwable t) {
        return t.getClass()
            .getSimpleName();
    }

    private static final class ItemScan {

        IItemList<IAEItemStack> items;
        IItemList<IAEFluidStack> fluids;
        int idx;
        int total;
        boolean fluid;
        Json.Arr rows = Json.arr();
    }

    private static final java.util.Map<String, ItemScan> ITEM_SCANS = new java.util.HashMap<String, ItemScan>();
    private static final java.util.Map<String, Json.Obj> ITEM_CACHE = new java.util.HashMap<String, Json.Obj>();
    private static final java.util.Map<String, Long> ITEM_TIME = new java.util.HashMap<String, Long>();

    /** Incremental item listing: the first call snapshots the storage, ticks build the rows. */
    public static Json.Obj items(Net n, String query, String kind, boolean refresh) {
        String key = n.id + "|" + (kind == null ? "item" : kind) + "|" + (query == null ? "" : query.trim().toLowerCase());
        synchronized (ITEM_SCANS) {
            ItemScan s = ITEM_SCANS.get(key);
            if (s == null) {
                Long at = ITEM_TIME.get(key);
                Json.Obj cached = ITEM_CACHE.get(key);
                if (!refresh && cached != null && at != null && System.currentTimeMillis() - at.longValue() < 120000L) {
                    return cached;
                }
                IGrid grid = gridOf(n);
                if (grid == null) return Json.obj().put("error", "offline");
                s = new ItemScan();
                s.fluid = "fluid".equals(kind);
                try {
                    IStorageGrid sg = grid.getCache(IStorageGrid.class);
                    if (sg == null) return Json.obj().put("error", "no-storage");
                    if (s.fluid) {
                        s.fluids = sg.getFluidInventory()
                            .getAvailableItems(AEApi.instance()
                                .storage()
                                .createFluidList());
                        s.total = s.fluids.size();
                    } else {
                        s.items = sg.getItemInventory()
                            .getAvailableItems(AEApi.instance()
                                .storage()
                                .createItemList());
                        s.total = s.items.size();
                    }
                } catch (Throwable t) {
                    return Json.obj().put("error", "read-failed");
                }
                ITEM_SCANS.put(key, s);
            }
            return Json.obj()
                .put("scanning", true)
                .put("done", s.idx)
                .put("total", s.total);
        }
    }

    /** Server tick: builds a slice of every running item scan. */
    public static void tickItems() {
        java.util.List<String> done = null;
        synchronized (ITEM_SCANS) {
            if (ITEM_SCANS.isEmpty()) return;
            for (java.util.Map.Entry<String, ItemScan> en : new java.util.ArrayList<java.util.Map.Entry<String, ItemScan>>(
                ITEM_SCANS.entrySet())) {
                String key = en.getKey();
                ItemScan s = en.getValue();
                int budget = 300;
                if (s.fluid) {
                    if (s.fluids != null) {
                        for (IAEFluidStack f : s.fluids) {
                            if (budget-- <= 0) break;
                            s.idx++;
                            if (f == null) continue;
                            s.rows.add(
                                Json.obj()
                                    .put("name", fluidDisplay(f))
                                    .put("count", f.getStackSize())
                                    .put("key", "fluid:" + f.getFluid()
                                        .getName())
                                    .put("item", "")
                                    .put("meta", 0));
                        }
                    }
                } else if (s.items != null) {
                    for (IAEItemStack it : s.items) {
                        if (budget-- <= 0) break;
                        s.idx++;
                        try {
                            ItemStack is = it.getItemStack();
                            if (is == null) continue;
                            s.rows.add(
                                Json.obj()
                                    .put("name", itemName(is))
                                    .put("nameEn", rawName(is))
                                    .put("item", registryName(is))
                                    .put("meta", is.func_77960_j())
                                    .put("count", it.getStackSize())
                                    .put("key", registryName(is) + "@" + is.func_77960_j())
                                    .put("craftable", it.isCraftable()));
                        } catch (Throwable ignored) {}
                    }
                }
                if (s.idx >= s.total) {
                    if (done == null) done = new java.util.ArrayList<String>();
                    done.add(key);
                }
            }
            if (done != null) {
                for (String key : done) {
                    ItemScan s = ITEM_SCANS.remove(key);
                    if (s == null) continue;
                    Json.Obj built = Json.obj()
                        .put("items", s.rows)
                        .put("total", s.rows.size())
                        .put("scanning", false);
                    ITEM_CACHE.put(key, built);
                    ITEM_TIME.put(key, Long.valueOf(System.currentTimeMillis()));
                }
            }
        }
    }

    private static String fluidDisplay(IAEFluidStack f) {
        try {
            return Lang.display(
                f.getFluid()
                    .getLocalizedName(f.getFluidStack()));
        } catch (Throwable t) {
            return "?";
        }
    }

    // ---------------------------------------------------------------- crafting tasks

    private static final java.util.Map<String, ICraftingLink> LINKS = new java.util.HashMap<String, ICraftingLink>();
    private static final java.util.Map<String, Json.Arr> TASK_NEEDS = new java.util.HashMap<String, Json.Arr>();

    /** Live view of every crafting CPU: what it runs, how far along, how big it is. */
    public static Json.Obj tasks(Net n) {
        Json.Obj o = Json.obj();
        IGrid grid = gridOf(n);
        if (grid == null) return o.put("error", "offline");
        ICraftingGrid cg = grid.getCache(ICraftingGrid.class);
        if (cg == null) return o.put("error", "no-crafting");
        Json.Arr arr = Json.arr();
        try {
            for (ICraftingCPU cpu : cg.getCpus()) {
                Json.Obj c = Json.obj();
                String name = cpu.getName();
                c.put("name", name);
                c.put("busy", cpu.isBusy());
                c.put("co", cpu.getCoProcessors());
                c.put("storage", cpu.getAvailableStorage());
                long start = 0, remaining = 0;
                String output = null;
                String taskId = null;
                try {
                    IAEItemStack out = cpu.getFinalOutput();
                    if (out != null && out.getItemStack() != null) {
                        output = itemName(out.getItemStack());
                        remaining = cpu.getRemainingItemCount();
                        start = cpu.getStartItemCount();
                    }
                } catch (Throwable ignored) {}
                if (output != null) {
                    c.put("output", output);
                    c.put("remaining", remaining);
                    c.put("start", start);
                    c.put("done", Math.max(0L, start - remaining));
                    c.put("percent", start > 0 ? (int) Math.round(100.0 * (start - remaining) / start) : 0);
                }
                // a job we started can be cancelled; in-game jobs cannot
                for (java.util.Map.Entry<String, ICraftingLink> en : LINKS.entrySet()) {
                    ICraftingLink l = en.getValue();
                    if (l == null || l.isDone() || l.isCanceled()) continue;
                    if (output != null) {
                        taskId = en.getKey();
                        break;
                    }
                }
                if (taskId != null) {
                    c.put("task", taskId);
                    Json.Arr needs = TASK_NEEDS.get(taskId);
                    if (needs != null) c.put("needs", needs);
                }
                arr.add(c);
            }
        } catch (Throwable t) {
            return o.put("error", "tasks-failed: " + t);
        }
        o.put("cpus", arr);
        return o;
    }

    /** Cancels a job this panel submitted (in-game jobs have no API handle). */
    public static Json.Obj cancel(Net n, String task) {
        ICraftingLink l = LINKS.get(task);
        if (l == null) return Json.obj().put("error", "not-panel-task");
        try {
            l.cancel();
            LINKS.remove(task);
            return Json.obj().put("ok", true);
        } catch (Throwable t) {
            return Json.obj().put("error", "cancel-failed");
        }
    }
}







