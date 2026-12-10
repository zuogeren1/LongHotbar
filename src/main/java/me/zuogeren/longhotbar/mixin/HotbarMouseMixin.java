package me.zuogeren.longhotbar.mixin;

//#if MC < 12102
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//$$ import net.minecraft.world.entity.player.Inventory;
//#else
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Minecraft;
//#endif
import me.zuogeren.longhotbar.LongHotbarMod;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 在无界面遮挡且非旁观者状态下，将鼠标滚轮直接交给扩展快捷栏控制器处理。 */
@Mixin(MouseHandler.class)
public abstract class HotbarMouseMixin {
//#if MC >= 12102
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(
            method = "onScroll(JDD)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;",
                            shift = At.Shift.BEFORE),
            cancellable = true)
    private void longHotbar$onMouseScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (!LongHotbarMod.isActive()) {
            return;
        }
        if (this.minecraft.player == null || this.minecraft.player.isSpectator()) {
            return;
        }
        ci.cancel();
        LongHotbarMod.controller().onMouseScroll(xOffset, yOffset);
    }
//#else
//$$     @WrapOperation(
//$$             method = "onScroll(JDD)V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"))
//$$     private void longHotbar$onMouseScroll(Inventory instance, double direction, Operation<Void> original) {
//$$         if (LongHotbarMod.isActive() && LongHotbarMod.controller().onLegacyMouseWheel(direction)) {
//$$             return;
//$$         }
//$$         original.call(instance, direction);
//$$     }
//#endif
}
