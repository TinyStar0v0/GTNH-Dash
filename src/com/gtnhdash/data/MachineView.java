package com.gtnhdash.data;

import java.util.ArrayList;
import java.util.List;

/** Immutable per-machine projection handed to the web layer. */
public final class MachineView {

    public int dim, x, y, z;
    public String name = "";
    public String nameZh = "";
    public String owner = "";
    public String ownerName = "";
    public String kind = "single";
    /** steam | electric */
    public String category = "electric";
    /** Mod tag: gt / gtnl / tst / gtsr, used to pick the right art for duplicate names. */
    public String mod = "";
    /** English name, used to derive texture paths (the client may be localised). */
    public String iconName = "";
    /** EU/t produced (generators); 0 for consumers. */
    public long gen;
    /** running | idle | stopped | unformed | disabled | error */
    public String status = "idle";
    public boolean active, enabled = true, formed = true;
    public int progress, total;
    public int euT;
    public long buffer, capacity;
    public String output = "";
    public String recipe = "";
    public String shutdown = "";
    public String shutdownId = "";
    public String iconItem = "";
    public int iconMeta;
    public String iconKey = "";
    public int tier = 0;
    public long voltage;
    public long amps;
    public List<String> info = new ArrayList<String>();

    public String id() {
        return dim + ":" + x + ":" + y + ":" + z;
    }
}
