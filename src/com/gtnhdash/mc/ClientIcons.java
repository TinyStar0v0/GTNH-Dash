package com.gtnhdash.mc;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Resolves the real texture path for an item stack through the client's registered icons.
 *
 * The icon name ("gregtech:blocks/foo/bar") maps 1:1 to a PNG inside the mod jar, which lets the
 * dashboard serve the exact sprite the game uses for a machine or item. On a dedicated server the
 * icon registry is empty, so callers must fall back to path guessing / placeholders.
 */
public final class ClientIcons {

    private ClientIcons() {}

    public static boolean available() {
        try {
            return FMLCommonHandler.instance()
                .getSide()
                .isClient();
        } catch (Throwable t) {
            return false;
        }
    }

    /** @return "/assets/&lt;domain&gt;/textures/&lt;path&gt;.png" or null. */
    public static String resolve(String itemId, int meta) {
        if (itemId == null || itemId.isEmpty()) return null;
        try {
            Item item = findItem(itemId);
            if (item == null) return null;
            ItemStack stack = new ItemStack(item, 1, meta);
            IIcon icon = stack.func_77954_c();
            if (icon == null) return null;
            String name = icon.func_94215_i();
            return toPath(name);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Item findItem(String itemId) {
        int colon = itemId.indexOf(':');
        String mod = colon > 0 ? itemId.substring(0, colon) : "minecraft";
        String name = colon > 0 ? itemId.substring(colon + 1) : itemId;
        Item item = GameRegistry.findItem(mod, name);
        if (item == null) item = GameRegistry.findItem("minecraft", name);
        return item;
    }

    /** "gregtech:blocks/multiblock/foo" -> "/assets/gregtech/textures/blocks/multiblock/foo.png" */
    public static String toPath(String iconName) {
        if (iconName == null || iconName.isEmpty()) return null;
        String domain = "minecraft";
        String path = iconName;
        int colon = iconName.indexOf(':');
        if (colon > 0) {
            domain = iconName.substring(0, colon);
            path = iconName.substring(colon + 1);
        }
        if (path.indexOf('/') < 0) path = "items/" + path;
        if (path.indexOf("..") >= 0) return null;
        return "/assets/" + domain + "/textures/" + path + ".png";
    }
}
