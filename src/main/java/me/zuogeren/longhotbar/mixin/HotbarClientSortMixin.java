package me.zuogeren.longhotbar.mixin;

import me.zuogeren.longhotbar.LongHotbarMod;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 适配 ClientSort：根据 LongHotbar 的换位映射与范围配置重写快捷栏槽位判定，
 * 避免切到扩展行打开背包/箱子整理或转移时把第 1 栏当作普通背包处理。
 */
@Mixin(
        targets = "dev.terminalmc.clientsort.client.inventory.helper.ContainerScreenHelper",
        remap = false)
public abstract class HotbarClientSortMixin {
    @Inject(method = "isHotbarSlot", at = @At("HEAD"), cancellable = true, require = 0)
    private static void longHotbar$overrideIsHotbarSlot(Slot slot, CallbackInfoReturnable<Boolean> cir) {
        if (LongHotbarMod.controller() == null) {
            return;
        }
        Boolean resolved = LongHotbarMod.controller().resolveClientSortHotbarSlot(slot);
        if (resolved != null) {
            cir.setReturnValue(resolved);
        }
    }
}
