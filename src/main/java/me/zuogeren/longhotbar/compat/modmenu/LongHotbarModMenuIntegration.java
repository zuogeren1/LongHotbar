package me.zuogeren.longhotbar.compat.modmenu;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import me.zuogeren.longhotbar.compat.cloth.LongHotbarConfigScreen;
import net.fabricmc.loader.api.FabricLoader;

/** Mod Menu 可选接入入口：仅当检测到 Cloth Config 时提供图形化配置界面。 */
public final class LongHotbarModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        if (!isClothConfigLoaded()) {
            return parent -> null;
        }
        return parent -> LongHotbarConfigScreen.create(parent);
    }

    private static boolean isClothConfigLoaded() {
        FabricLoader loader = FabricLoader.getInstance();
        return loader.isModLoaded("cloth-config") || loader.isModLoaded("cloth-config2");
    }
}
