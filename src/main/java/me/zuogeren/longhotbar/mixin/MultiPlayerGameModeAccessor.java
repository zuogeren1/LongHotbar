package me.zuogeren.longhotbar.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 用于在切换本地快捷栏后立即向服务端同步选中的快捷栏槽位。 */
@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessor {
    @Invoker("ensureHasSentCarriedItem")
    void longHotbar$ensureHasSentCarriedItem();
}
