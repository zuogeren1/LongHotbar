package me.zuogeren.longhotbar.mixin;

import me.zuogeren.longhotbar.LongHotbarMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 监听 ClientSort 生存模式整理执行，待其点击队列完成后自动重排 LongHotbar 视觉行映射。 */
@Mixin(
        targets = "dev.terminalmc.clientsort.client.inventory.operator.client.ClientSurvivalOperator",
        remap = false)
public abstract class HotbarClientSortSurvivalMixin {
    @Inject(method = "sort([IZ)V", at = @At("RETURN"), require = 0)
    private void longHotbar$onSurvivalSort(int[] sortedIndices, boolean reverse, CallbackInfo ci) {
        if (LongHotbarMod.controller() != null) {
            LongHotbarMod.controller().onClientSortOperatorStarted(this);
        }
    }
}
