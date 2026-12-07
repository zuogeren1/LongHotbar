package me.zuogeren.longhotbar.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;

/** 兼容不同 MC 版本的客户端界面与覆盖层查询工具。 */
public final class ClientScreens {
    private ClientScreens() {}

    public static Screen current(Minecraft mc) {
        if (mc == null) {
            return null;
        }
//#if MC >= 260200
        return mc.gui.screen();
//#else
//$$         return mc.screen;
//#endif
    }

    public static Overlay overlay(Minecraft mc) {
        if (mc == null) {
            return null;
        }
//#if MC >= 260200
        return mc.gui.overlay();
//#else
//$$         return mc.getOverlay();
//#endif
    }

    public static boolean hasScreenOrOverlay(Minecraft mc) {
        return current(mc) != null || overlay(mc) != null;
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        if (mc == null) {
            return;
        }
//#if MC >= 260200
        mc.gui.setScreen(screen);
//#else
//$$         mc.setScreen(screen);
//#endif
    }
}
