package me.zuogeren.longhotbar.mixin;

import me.zuogeren.longhotbar.LongHotbarMod;
//#if MC >= 260200
import net.minecraft.client.gui.Gui;
//#else
//$$ import net.minecraft.client.Minecraft;
//#endif
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 监听容器界面打开与关闭，支持“打开容器自动归位”并在界面打开时清理挂起防抖。 */
//#if MC >= 260200
@Mixin(Gui.class)
//#else
//$$ @Mixin(Minecraft.class)
//#endif
public abstract class HotbarScreenMixin {
    @Inject(method = "setScreen(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"))
    private void longHotbar$onBeforeSetScreen(Screen guiScreen, CallbackInfo ci) {
        if (LongHotbarMod.controller() != null) {
            LongHotbarMod.controller().onContainerScreenOpening(guiScreen);
        }
    }

    @Inject(method = "setScreen(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("TAIL"))
    private void longHotbar$onAfterSetScreen(Screen guiScreen, CallbackInfo ci) {
        if (guiScreen == null && LongHotbarMod.controller() != null) {
            LongHotbarMod.controller().onContainerScreenClosed();
        }
    }
}
