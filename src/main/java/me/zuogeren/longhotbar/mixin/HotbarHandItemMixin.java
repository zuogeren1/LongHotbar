package me.zuogeren.longhotbar.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 260300
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
//#else
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#if MC >= 12109
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//#else
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//#endif
//$$ import net.minecraft.client.renderer.ItemInHandRenderer;
//#endif
import me.zuogeren.longhotbar.LongHotbarMod;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 开启“立即切换手持预览”后，第一人称手持物品直接跟随扩展栏选区切换，不等防抖或服务端同步。 */
//#if MC >= 260300
@Mixin(FirstPersonHandsAndItems.class)
//#else
//$$ @Mixin(ItemInHandRenderer.class)
//#endif
public abstract class HotbarHandItemMixin {

    @Shadow
    private ItemStack mainHandItem;

    @Unique
    private static boolean longHotbar$isInstantPreviewEnabled() {
        return LongHotbarMod.isActive() && LongHotbarMod.config().instantVisualHeldItem;
    }

    @Unique
    private void longHotbar$syncMainHandPreview(LocalPlayer player) {
        if (player == null || !longHotbar$isInstantPreviewEnabled()) {
            return;
        }
        ItemStack desired = LongHotbarMod.controller().resolveVisualSelectedItem(player);
        if (this.mainHandItem != desired) {
            this.mainHandItem = desired;
        }
    }

//#if MC >= 260300
    @WrapOperation(
            method = "tick(Lnet/minecraft/client/player/LocalPlayer;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack longHotbar$overrideTickMainHandItem(LocalPlayer instance, Operation<ItemStack> original) {
        if (longHotbar$isInstantPreviewEnabled()) {
            return LongHotbarMod.controller().resolveVisualSelectedItem(instance);
        }
        return original.call(instance);
    }

    @WrapOperation(
            method = "tick(Lnet/minecraft/client/player/LocalPlayer;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/FirstPersonHandsAndItems;shouldInstantlyReplaceVisibleItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/client/player/LocalPlayer;)Z"))
    private boolean longHotbar$instantReplaceOnTick(
            FirstPersonHandsAndItems instance,
            ItemStack currentlyVisibleItem,
            ItemStack expectedItem,
            LocalPlayer player,
            Operation<Boolean> original) {
        if (currentlyVisibleItem == this.mainHandItem && longHotbar$isInstantPreviewEnabled()) {
            return true;
        }
        return original.call(instance, currentlyVisibleItem, expectedItem, player);
    }

    @Inject(
            method =
                    "extractRenderState(Lnet/minecraft/client/player/LocalPlayer;FLnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V",
            at = @At("HEAD"))
    private void longHotbar$syncBeforeExtract(
            LocalPlayer player, float partialTicks, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        longHotbar$syncMainHandPreview(player);
    }

    @WrapOperation(
            method =
                    "evaluateWhichHandsToRender(Lnet/minecraft/client/player/LocalPlayer;)Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState$HandRenderSelection;",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"),
            require = 0)
    private static ItemStack longHotbar$overrideEvaluateMainHandItem(
            LocalPlayer instance, Operation<ItemStack> original) {
        if (longHotbar$isInstantPreviewEnabled()) {
            return LongHotbarMod.controller().resolveVisualSelectedItem(instance);
        }
        return original.call(instance);
    }
//#else
//$$     @WrapOperation(
//$$             method = "tick()V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
//$$     private static ItemStack longHotbar$overrideTickMainHandItem(LocalPlayer instance, Operation<ItemStack> original) {
//$$         if (longHotbar$isInstantPreviewEnabled()) {
//$$             return LongHotbarMod.controller().resolveVisualSelectedItem(instance);
//$$         }
//$$         return original.call(instance);
//$$     }
//$$
//#if MC >= 12104
//$$     @WrapOperation(
//$$             method = "tick()V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/renderer/ItemInHandRenderer;shouldInstantlyReplaceVisibleItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
//$$     private boolean longHotbar$instantReplaceOnTick(
//$$             ItemInHandRenderer instance,
//$$             ItemStack currentlyVisibleItem,
//$$             ItemStack expectedItem,
//$$             Operation<Boolean> original) {
//$$         if (currentlyVisibleItem == this.mainHandItem && longHotbar$isInstantPreviewEnabled()) {
//$$             return true;
//$$         }
//$$         return original.call(instance, currentlyVisibleItem, expectedItem);
//$$     }
//#else
//$$     @WrapOperation(
//$$             method = "tick()V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/world/item/ItemStack;matches(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
//$$     private boolean longHotbar$instantReplaceOnTick(
//$$             ItemStack currentlyVisibleItem, ItemStack expectedItem, Operation<Boolean> original) {
//$$         if (currentlyVisibleItem == this.mainHandItem && longHotbar$isInstantPreviewEnabled()) {
//$$             return true;
//$$         }
//$$         return original.call(currentlyVisibleItem, expectedItem);
//$$     }
//#endif
//$$
//#if MC >= 260200
//$$     @Inject(
//$$             method =
//$$                     "submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/player/LocalPlayer;I)V",
//$$             at = @At("HEAD"))
//$$     private void longHotbar$syncBeforeRender(
//$$             float partialTicks,
//$$             PoseStack poseStack,
//$$             SubmitNodeCollector submitNodeCollector,
//$$             LocalPlayer player,
//$$             int lightCoords,
//$$             CallbackInfo ci) {
//$$         longHotbar$syncMainHandPreview(player);
//$$     }
//#elseif MC >= 12109
//$$     @Inject(
//$$             method =
//$$                     "renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/player/LocalPlayer;I)V",
//$$             at = @At("HEAD"))
//$$     private void longHotbar$syncBeforeRender(
//$$             float partialTicks,
//$$             PoseStack poseStack,
//$$             SubmitNodeCollector submitNodeCollector,
//$$             LocalPlayer player,
//$$             int lightCoords,
//$$             CallbackInfo ci) {
//$$         longHotbar$syncMainHandPreview(player);
//$$     }
//#else
//$$     @Inject(
//$$             method =
//$$                     "renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
//$$             at = @At("HEAD"))
//$$     private void longHotbar$syncBeforeRender(
//$$             float partialTicks,
//$$             PoseStack poseStack,
//$$             MultiBufferSource.BufferSource bufferSource,
//$$             LocalPlayer player,
//$$             int lightCoords,
//$$             CallbackInfo ci) {
//$$         longHotbar$syncMainHandPreview(player);
//$$     }
//#endif
//$$
//$$     @WrapOperation(
//$$             method =
//$$                     "evaluateWhichHandsToRender(Lnet/minecraft/client/player/LocalPlayer;)Lnet/minecraft/client/renderer/ItemInHandRenderer$HandRenderSelection;",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"),
//$$             require = 0)
//$$     private static ItemStack longHotbar$overrideEvaluateMainHandItem(
//$$             LocalPlayer instance, Operation<ItemStack> original) {
//$$         if (longHotbar$isInstantPreviewEnabled()) {
//$$             return LongHotbarMod.controller().resolveVisualSelectedItem(instance);
//$$         }
//$$         return original.call(instance);
//$$     }
//#endif
}
