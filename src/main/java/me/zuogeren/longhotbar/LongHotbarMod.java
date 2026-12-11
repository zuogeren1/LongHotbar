package me.zuogeren.longhotbar;

import com.mojang.blaze3d.platform.InputConstants;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.hotbar.HotbarController;
import me.zuogeren.longhotbar.hotbar.HotbarLayoutMode;
import me.zuogeren.longhotbar.util.ClientScreens;
import me.zuogeren.longhotbar.util.GuiCompat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//#if MC >= 260000
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//#else
//$$ import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//#endif
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
//#if MC >= 12109
import net.minecraft.resources.Identifier;
//#endif

/** LongHotbar 独立客户端 Mod 入口：负责配置加载、按键注册与客户端生命周期钩子。 */
public final class LongHotbarMod implements ClientModInitializer {
    public static final String MOD_ID = "long-hotbar";

    private static LongHotbarConfig config = new LongHotbarConfig();
    private static HotbarController controller;

    private static KeyMapping toggleKey;
    private static KeyMapping nextRowKey;
    private static KeyMapping prevRowKey;
    private static KeyMapping toggleLayoutKey;
    private static KeyMapping resetMappingKey;
    private static KeyMapping boostScrollKey;

    private static LocalPlayer lastPlayer;
    private static ClientLevel lastLevel;

    @Override
    public void onInitializeClient() {
        config = LongHotbarConfig.load();
        controller = new HotbarController(config);

//#if MC >= 12109
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
//#else
//$$         String category = "key.category.long-hotbar.main";
//#endif

        toggleKey = registerKey("key.long-hotbar.toggle", InputConstants.UNKNOWN.getValue(), category);
        nextRowKey = registerKey("key.long-hotbar.next_row", InputConstants.UNKNOWN.getValue(), category);
        prevRowKey = registerKey("key.long-hotbar.prev_row", InputConstants.UNKNOWN.getValue(), category);
        toggleLayoutKey = registerKey("key.long-hotbar.toggle_layout", InputConstants.UNKNOWN.getValue(), category);
        resetMappingKey = registerKey("key.long-hotbar.reset_mapping", InputConstants.UNKNOWN.getValue(), category);
        boostScrollKey = registerKey("key.long-hotbar.boost_scroll", InputConstants.KEY_LALT, category);

        ClientTickEvents.START_CLIENT_TICK.register(LongHotbarMod::onStartClientTick);
        ClientTickEvents.END_CLIENT_TICK.register(LongHotbarMod::onEndClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> controller.onResetWorldOrPlayer());
    }

//#if MC >= 12109
    private static KeyMapping registerKey(String translationKey, int defaultKey, KeyMapping.Category category) {
//#else
//$$     private static KeyMapping registerKey(String translationKey, int defaultKey, String category) {
//#endif
//#if MC >= 260000
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(translationKey, defaultKey, category));
//#else
//$$         return KeyBindingHelper.registerKeyBinding(new KeyMapping(translationKey, defaultKey, category));
//#endif
    }

    private static void onStartClientTick(Minecraft mc) {
        if (controller == null) {
            return;
        }
        if (mc.player != lastPlayer || mc.level != lastLevel) {
            lastPlayer = mc.player;
            lastLevel = mc.level;
            controller.onResetWorldOrPlayer();
        }

        handleHotkeys(mc);
        controller.tick();
    }

    private static void onEndClientTick(Minecraft mc) {
        if (controller == null || mc.player != lastPlayer || mc.level != lastLevel) {
            return;
        }
        controller.flushDuePendingSwap();
    }

    private static void handleHotkeys(Minecraft mc) {
        if (ClientScreens.hasScreenOrOverlay(mc) || mc.player == null) {
            consumePendingClicks();
            return;
        }
        while (toggleKey.consumeClick()) {
            setEnabled(!config.enabled);
            GuiCompat.sendOverlay(
                    mc.player,
                    GuiCompat.translatable(
                            config.enabled ? "message.long-hotbar.enabled" : "message.long-hotbar.disabled"));
        }
        while (nextRowKey.consumeClick()) {
            if (isActive()) {
                controller.stepDisplayedRow(1);
            }
        }
        while (prevRowKey.consumeClick()) {
            if (isActive()) {
                controller.stepDisplayedRow(-1);
            }
        }
        while (toggleLayoutKey.consumeClick()) {
            if (isActive()) {
                HotbarLayoutMode[] modes = HotbarLayoutMode.values();
                HotbarLayoutMode next = modes[(config.layoutMode.ordinal() + 1) % modes.length];
                config.layoutMode = next;
                config.save();
                String msgKey = switch (next) {
                    case VERTICAL -> "message.long-hotbar.layout.vertical";
                    case HORIZONTAL -> "message.long-hotbar.layout.horizontal";
                    case CUSTOM -> "message.long-hotbar.layout.custom";
                };
                GuiCompat.sendOverlay(mc.player, GuiCompat.translatable(msgKey));
            }
        }
        while (resetMappingKey.consumeClick()) {
            if (isActive() && controller.resetVisualMappingToPhysical()) {
                GuiCompat.sendOverlay(mc.player, GuiCompat.translatable("message.long-hotbar.reset_mapping"));
            }
        }
    }

    private static void consumePendingClicks() {
        while (toggleKey.consumeClick()) {
            // 界面打开期间忽略并清空积压点击
        }
        while (nextRowKey.consumeClick()) {
            // 同上
        }
        while (prevRowKey.consumeClick()) {
            // 同上
        }
        while (toggleLayoutKey.consumeClick()) {
            // 同上
        }
        while (resetMappingKey.consumeClick()) {
            // 同上
        }
        while (boostScrollKey.consumeClick()) {
            // 同上
        }
    }

    public static boolean isBoostScrollDown() {
        return boostScrollKey != null && boostScrollKey.isDown();
    }

    public static LongHotbarConfig config() {
        return config;
    }

    public static HotbarController controller() {
        return controller;
    }

    public static boolean isActive() {
        return controller != null && config.enabled;
    }

    public static void setEnabled(boolean enabled) {
        if (config.enabled == enabled) {
            return;
        }
        config.enabled = enabled;
        config.save();
        if (controller != null) {
            if (enabled) {
                controller.onEnable();
            } else {
                controller.onDisable();
            }
        }
    }
}
