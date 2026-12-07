package me.zuogeren.longhotbar.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.zuogeren.longhotbar.LongHotbarMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在原版处理按键动作前冲刷防抖换手包，并接管数字键 1~9 选择快捷栏。 */
@Mixin(Minecraft.class)
public abstract class HotbarMinecraftMixin {
    @Inject(method = "handleKeybinds()V", at = @At("HEAD"))
    private void longHotbar$onPreHandleKeybinds(CallbackInfo ci) {
        if (LongHotbarMod.isActive()) {
            LongHotbarMod.controller().onPreHandleInput();
        }
    }

    @WrapOperation(
            method = "handleKeybinds()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
    private void longHotbar$onNumberKeySelect(Inventory instance, int slot, Operation<Void> original) {
        if (LongHotbarMod.isActive() && LongHotbarMod.controller().onNumberKeySelect(slot)) {
            return;
        }
        original.call(instance, slot);
    }

    @Inject(method = "pickBlockOrEntity()V", at = @At("HEAD"), cancellable = true)
    private void longHotbar$onPickBlockOrEntity(CallbackInfo ci) {
        if (LongHotbarMod.isActive() && LongHotbarMod.controller().onPickBlockOrEntity()) {
            ci.cancel();
        }
    }
}
