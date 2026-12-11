package me.zuogeren.longhotbar.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC < 12000
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.hotbar.HotbarRenderer;
import me.zuogeren.longhotbar.util.GuiCompat;
//#if MC >= 12100
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
//#if MC >= 260200
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.contextualbar.ContextualBar;
//#elseif MC >= 12106
//$$ import net.minecraft.client.gui.Gui;
//$$ import net.minecraft.client.gui.contextualbar.ContextualBarRenderer;
//#elseif MC >= 12000
//$$ import net.minecraft.client.gui.Gui;
//$$ import net.minecraft.world.entity.PlayerRideableJumping;
//#else
//$$ import net.minecraft.client.gui.Gui;
//#endif
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//#if MC < 12005
//$$ import org.spongepowered.asm.mixin.injection.Slice;
//#endif
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 扩展快捷栏的 HUD 接管钩子。
 *
 * <p>未启用时首行直接放行，不影响原版与任何其他 HUD 模组的渲染与坐标。
 */
//#if MC >= 260200
@Mixin(Hud.class)
//#else
//$$ @Mixin(Gui.class)
//#endif
public abstract class HotbarHudMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

//#if MC < 12106
//$$     @Unique
//$$     private boolean longHotbar$experienceShiftActive;
//$$     @Unique
//$$     private boolean longHotbar$overlayShiftActive;
//#endif

    @Unique
    private boolean longHotbar$beginVerticalShift(
//#if MC >= 12000
            GuiGraphicsExtractor graphics
//#else
//$$             PoseStack graphics
//#endif
            ) {
        float shift = HotbarRenderer.computeVerticalHudShift(this.minecraft);
        if (shift == 0.0F) {
            return false;
        }
        GuiCompat.pushPose(graphics);
        GuiCompat.translate(graphics, 0.0F, -shift);
        return true;
    }

    @Unique
    private static void longHotbar$endVerticalShift(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            boolean shifted) {
        if (shifted) {
            GuiCompat.popPose(graphics);
        }
    }

    @WrapOperation(
            method = "tick()V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 12105
                                    "Lnet/minecraft/world/entity/player/Inventory;getSelectedItem()Lnet/minecraft/world/item/ItemStack;"),
//#else
//$$                                     "Lnet/minecraft/world/entity/player/Inventory;getSelected()Lnet/minecraft/world/item/ItemStack;"),
//#endif
            require = 0)
    private ItemStack longHotbar$overrideSelectedItemNameTick(
            Inventory instance, Operation<ItemStack> original) {
        if (LongHotbarMod.isActive()
                && LongHotbarMod.config().instantVisualHeldItem
                && this.minecraft.player != null) {
            return LongHotbarMod.controller().resolveVisualSelectedItem(this.minecraft.player);
        }
        return original.call(instance);
    }

//#if MC >= 260400
//$$     @Inject(
//$$             method =
//$$                     "extractItemHotbar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//$$             at = @At("HEAD"),
//$$             cancellable = true,
//$$             require = 0)
//$$     private void longHotbar$renderMultiHotbar(GuiGraphicsExtractor graphics, CallbackInfo ci) {
//$$         if (!LongHotbarMod.isActive()) {
//$$             return;
//$$         }
//$$         ci.cancel();
//$$         HotbarRenderer.render(graphics, graphics.deltaTracker());
//$$     }
//#elseif MC >= 260000
    @Inject(
            method =
                    "extractItemHotbar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void longHotbar$renderMultiHotbar(
            GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!LongHotbarMod.isActive()) {
            return;
        }
        ci.cancel();
        HotbarRenderer.render(graphics, deltaTracker);
    }
//#elseif MC >= 12100
//$$     @Inject(
//$$             method = "renderItemHotbar(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//$$             at = @At("HEAD"),
//$$             cancellable = true,
//$$             require = 0)
//$$     private void longHotbar$renderMultiHotbar(
//$$             GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
//$$         if (!LongHotbarMod.isActive()) {
//$$             return;
//$$         }
//$$         ci.cancel();
//$$         HotbarRenderer.render(graphics, deltaTracker);
//$$     }
//#elseif MC >= 12005
//$$     @Inject(
//$$             method = "renderItemHotbar(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//$$             at = @At("HEAD"),
//$$             cancellable = true,
//$$             require = 0)
//$$     private void longHotbar$renderMultiHotbar(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//$$         if (!LongHotbarMod.isActive()) {
//$$             return;
//$$         }
//$$         ci.cancel();
//$$         HotbarRenderer.render(graphics, partialTick);
//$$     }
//#elseif MC >= 12000
//$$     @Inject(
//$$             method = "renderHotbar(FLnet/minecraft/client/gui/GuiGraphics;)V",
//$$             at = @At("HEAD"),
//$$             cancellable = true,
//$$             require = 0)
//$$     private void longHotbar$renderMultiHotbar(float partialTick, GuiGraphics graphics, CallbackInfo ci) {
//$$         if (!LongHotbarMod.isActive()) {
//$$             return;
//$$         }
//$$         ci.cancel();
//$$         HotbarRenderer.render(graphics, partialTick);
//$$     }
//#else
//$$     @Inject(
//$$             method = "renderHotbar(FLcom/mojang/blaze3d/vertex/PoseStack;)V",
//$$             at = @At("HEAD"),
//$$             cancellable = true,
//$$             require = 0)
//$$     private void longHotbar$renderMultiHotbar(float partialTick, PoseStack graphics, CallbackInfo ci) {
//$$         if (!LongHotbarMod.isActive()) {
//$$             return;
//$$         }
//$$         ci.cancel();
//$$         HotbarRenderer.render(graphics, partialTick);
//$$     }
//#endif

    @WrapOperation(
            method =
//#if MC >= 260400
//$$                     "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//#elseif MC >= 260000
                    "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12100
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12005
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#elseif MC >= 12000
//$$                     "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#else
//$$                     "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/Hud;extractPlayerHealth(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/Gui;extractPlayerHealth(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//#elseif MC >= 12000
//$$                                     "Lnet/minecraft/client/gui/Gui;renderPlayerHealth(Lnet/minecraft/client/gui/GuiGraphics;)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/Gui;renderPlayerHealth(Lcom/mojang/blaze3d/vertex/PoseStack;)V"),
//#endif
            require = 0)
    private void longHotbar$shiftPlayerHealth(
//#if MC >= 260200
            Hud instance,
//#else
//$$             Gui instance,
//#endif
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(instance, graphics);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }

    @WrapOperation(
            method =
//#if MC >= 260400
//$$                     "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//#elseif MC >= 260000
                    "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12100
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12005
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#elseif MC >= 12000
//$$                     "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#else
//$$                     "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/Hud;extractVehicleHealth(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/Gui;extractVehicleHealth(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//#elseif MC >= 12000
//$$                                     "Lnet/minecraft/client/gui/Gui;renderVehicleHealth(Lnet/minecraft/client/gui/GuiGraphics;)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/Gui;renderVehicleHealth(Lcom/mojang/blaze3d/vertex/PoseStack;)V"),
//#endif
            require = 0)
    private void longHotbar$shiftVehicleHealth(
//#if MC >= 260200
            Hud instance,
//#else
//$$             Gui instance,
//#endif
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(instance, graphics);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }

    @WrapOperation(
            method =
//#if MC >= 260400
//$$                     "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//#elseif MC >= 260000
                    "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12100
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12005
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#elseif MC >= 12000
//$$                     "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#else
//$$                     "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/Hud;extractSelectedItemName(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/Gui;extractSelectedItemName(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//#elseif MC >= 12000
//$$                                     "Lnet/minecraft/client/gui/Gui;renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/Gui;renderSelectedItemName(Lcom/mojang/blaze3d/vertex/PoseStack;)V"),
//#endif
            require = 0)
    private void longHotbar$shiftSelectedItemName(
//#if MC >= 260200
            Hud instance,
//#else
//$$             Gui instance,
//#endif
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(instance, graphics);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }

//#if MC >= 12106
//#if MC >= 260400
//$$     @WrapOperation(
//$$             method = "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftContextualBarBackground(
//$$             ContextualBar instance, GuiGraphicsExtractor graphics, Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, graphics);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//#else
    @WrapOperation(
            method =
//#if MC >= 260000
                    "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"),
//#endif
            require = 0)
    private void longHotbar$shiftContextualBarBackground(
//#if MC >= 260200
            ContextualBar instance,
//#else
//$$             ContextualBarRenderer instance,
//#endif
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker,
            Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(instance, graphics, deltaTracker);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }
//#endif

    @WrapOperation(
            method =
//#if MC >= 260400
//$$                     "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//#elseif MC >= 260000
                    "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;I)V"),
//#endif
            require = 0)
    private void longHotbar$shiftExperienceLevel(
            GuiGraphicsExtractor graphics, Font font, int level, Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(graphics, font, level);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }

//#if MC >= 260400
//$$     @WrapOperation(
//$$             method = "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftContextualBarRenderState(
//$$             ContextualBar instance, GuiGraphicsExtractor graphics, Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, graphics);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//#else
    @WrapOperation(
            method =
//#if MC >= 260000
                    "extractHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/contextualbar/ContextualBarRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"),
//#endif
            require = 0)
    private void longHotbar$shiftContextualBarRenderState(
//#if MC >= 260200
            ContextualBar instance,
//#else
//$$             ContextualBarRenderer instance,
//#endif
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker,
            Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(instance, graphics, deltaTracker);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }
//#endif

//#if MC >= 260400
//$$     @WrapOperation(
//$$             method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Hud;extractOverlayMessage(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftOverlayMessage(Hud instance, GuiGraphicsExtractor graphics, Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, graphics);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//#else
    @WrapOperation(
            method =
//#if MC >= 260000
                    "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#endif
            at =
                    @At(
                            value = "INVOKE",
                            target =
//#if MC >= 260200
                                    "Lnet/minecraft/client/gui/Hud;extractOverlayMessage(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"),
//#elseif MC >= 260000
//$$                                     "Lnet/minecraft/client/gui/Gui;extractOverlayMessage(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"),
//#else
//$$                                     "Lnet/minecraft/client/gui/Gui;renderOverlayMessage(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"),
//#endif
            require = 0)
    private void longHotbar$shiftOverlayMessage(
//#if MC >= 260200
            Hud instance,
//#else
//$$             Gui instance,
//#endif
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker,
            Operation<Void> original) {
        boolean shifted = longHotbar$beginVerticalShift(graphics);
        try {
            original.call(instance, graphics, deltaTracker);
        } finally {
            longHotbar$endVerticalShift(graphics, shifted);
        }
    }
//#endif
//#else
//#if MC >= 12000
//$$     @WrapOperation(
//$$             method =
//#if MC >= 12100
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12005
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#else
//$$                     "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#endif
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Gui;renderJumpMeter(Lnet/minecraft/world/entity/PlayerRideableJumping;Lnet/minecraft/client/gui/GuiGraphics;I)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftJumpMeter(
//$$             Gui instance,
//$$             PlayerRideableJumping jumping,
//$$             GuiGraphics graphics,
//$$             int x,
//$$             Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, jumping, graphics, x);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//$$
//$$     @WrapOperation(
//$$             method =
//#if MC >= 12100
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#elseif MC >= 12005
//$$                     "renderHotbarAndDecorations(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#else
//$$                     "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#endif
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target = "Lnet/minecraft/client/gui/Gui;renderExperienceBar(Lnet/minecraft/client/gui/GuiGraphics;I)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftExperienceBar(
//$$             Gui instance, GuiGraphics graphics, int x, Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, graphics, x);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//#else
//$$     @WrapOperation(
//$$             method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Gui;renderJumpMeter(Lcom/mojang/blaze3d/vertex/PoseStack;I)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftJumpMeter(
//$$             Gui instance, PoseStack graphics, int x, Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, graphics, x);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//$$
//$$     @WrapOperation(
//$$             method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Gui;renderExperienceBar(Lcom/mojang/blaze3d/vertex/PoseStack;I)V"),
//$$             require = 0)
//$$     private void longHotbar$shiftExperienceBar(
//$$             Gui instance, PoseStack graphics, int x, Operation<Void> original) {
//$$         boolean shifted = longHotbar$beginVerticalShift(graphics);
//$$         try {
//$$             original.call(instance, graphics, x);
//$$         } finally {
//$$             longHotbar$endVerticalShift(graphics, shifted);
//$$         }
//$$     }
//#endif
//$$
//#if MC >= 12005
//$$     @Inject(
//$$             method =
//#if MC >= 12100
//$$                     "renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#endif
//$$             at = @At("HEAD"),
//$$             require = 0)
//$$     private void longHotbar$beginExperienceLevelShift(
//#if MC >= 12100
//$$             GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
//#else
//$$             GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//#endif
//$$         this.longHotbar$experienceShiftActive = longHotbar$beginVerticalShift(graphics);
//$$     }
//$$
//$$     @Inject(
//$$             method =
//#if MC >= 12100
//$$                     "renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderExperienceLevel(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#endif
//$$             at = @At("RETURN"),
//$$             require = 0)
//$$     private void longHotbar$endExperienceLevelShift(
//#if MC >= 12100
//$$             GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
//#else
//$$             GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//#endif
//$$         longHotbar$endVerticalShift(graphics, this.longHotbar$experienceShiftActive);
//$$         this.longHotbar$experienceShiftActive = false;
//$$     }
//$$
//$$     @Inject(
//$$             method =
//#if MC >= 12100
//$$                     "renderOverlayMessage(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderOverlayMessage(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#endif
//$$             at = @At("HEAD"),
//$$             require = 0)
//$$     private void longHotbar$beginOverlayMessageShift(
//#if MC >= 12100
//$$             GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
//#else
//$$             GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//#endif
//$$         this.longHotbar$overlayShiftActive = longHotbar$beginVerticalShift(graphics);
//$$     }
//$$
//$$     @Inject(
//$$             method =
//#if MC >= 12100
//$$                     "renderOverlayMessage(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
//#else
//$$                     "renderOverlayMessage(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//#endif
//$$             at = @At("RETURN"),
//$$             require = 0)
//$$     private void longHotbar$endOverlayMessageShift(
//#if MC >= 12100
//$$             GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
//#else
//$$             GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//#endif
//$$         longHotbar$endVerticalShift(graphics, this.longHotbar$overlayShiftActive);
//$$         this.longHotbar$overlayShiftActive = false;
//$$     }
//#elseif MC >= 12000
//$$     @Inject(
//$$             method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//$$             slice =
//$$                     @Slice(
//$$                             from = @At(value = "CONSTANT", args = "stringValue=overlayMessage"),
//$$                             to = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;titleTime:I")),
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Gui;drawBackdrop(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;III)V",
//$$                             shift = At.Shift.BEFORE),
//$$             require = 0)
//$$     private void longHotbar$beginOverlayMessageShift(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//$$         this.longHotbar$overlayShiftActive = longHotbar$beginVerticalShift(graphics);
//$$     }
//$$
//$$     @Inject(
//$$             method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V",
//$$             slice =
//$$                     @Slice(
//$$                             from = @At(value = "CONSTANT", args = "stringValue=overlayMessage"),
//$$                             to = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;titleTime:I")),
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I",
//$$                             shift = At.Shift.AFTER),
//$$             require = 0)
//$$     private void longHotbar$endOverlayMessageShift(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
//$$         longHotbar$endVerticalShift(graphics, this.longHotbar$overlayShiftActive);
//$$         this.longHotbar$overlayShiftActive = false;
//$$     }
//#else
//$$     @Inject(
//$$             method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//$$             slice =
//$$                     @Slice(
//$$                             from = @At(value = "CONSTANT", args = "stringValue=overlayMessage"),
//$$                             to = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;titleTime:I")),
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Gui;drawBackdrop(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/gui/Font;III)V",
//$$                             shift = At.Shift.BEFORE),
//$$             require = 0)
//$$     private void longHotbar$beginOverlayMessageShift(PoseStack graphics, float partialTick, CallbackInfo ci) {
//$$         this.longHotbar$overlayShiftActive = longHotbar$beginVerticalShift(graphics);
//$$     }
//$$
//$$     @Inject(
//$$             method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
//$$             slice =
//$$                     @Slice(
//$$                             from = @At(value = "CONSTANT", args = "stringValue=overlayMessage"),
//$$                             to = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;titleTime:I")),
//$$             at =
//$$                     @At(
//$$                             value = "INVOKE",
//$$                             target =
//$$                                     "Lnet/minecraft/client/gui/Font;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/network/chat/Component;FFI)I",
//$$                             shift = At.Shift.AFTER),
//$$             require = 0)
//$$     private void longHotbar$endOverlayMessageShift(PoseStack graphics, float partialTick, CallbackInfo ci) {
//$$         longHotbar$endVerticalShift(graphics, this.longHotbar$overlayShiftActive);
//$$         this.longHotbar$overlayShiftActive = false;
//$$     }
//#endif
//#endif
}
