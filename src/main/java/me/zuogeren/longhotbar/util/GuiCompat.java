package me.zuogeren.longhotbar.util;

//#if MC < 11900
//$$ import net.minecraft.network.chat.TextComponent;
//$$ import net.minecraft.network.chat.TranslatableComponent;
//#endif
//#if MC < 12000
//$$ import com.mojang.blaze3d.systems.RenderSystem;
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//$$ import com.mojang.math.Vector3f;
//$$ import net.minecraft.client.gui.GuiComponent;
//$$ import net.minecraft.client.renderer.GameRenderer;
//#elseif MC < 12106
//$$ import com.mojang.blaze3d.systems.RenderSystem;
//$$ import com.mojang.math.Axis;
//#endif
import net.minecraft.client.AttackIndicatorStatus;
//#if MC >= 12100
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
//#if MC >= 260400
//$$ import net.minecraft.client.gui.GuiPipeline;
//#elseif MC >= 12106
import net.minecraft.client.renderer.RenderPipelines;
//#elseif MC >= 12102
//$$ import net.minecraft.client.renderer.RenderType;
//#endif
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
//#if MC < 12109
//$$ import net.minecraft.client.gui.screens.Screen;
//#endif
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
//#if MC >= 260000
import net.minecraft.world.inventory.ContainerInput;
//#else
//$$ import net.minecraft.world.inventory.ClickType;
//#endif
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** 跨版本客户端兼容工具：隔离渲染管线、矩阵栈、背包槽位与输入状态 API 差异。 */
public final class GuiCompat {
//#if MC >= 12002
    private static final Identifier HOTBAR_SPRITE = vanillaId("hud/hotbar");
    private static final Identifier HOTBAR_SELECTION_SPRITE = vanillaId("hud/hotbar_selection");
    private static final Identifier HOTBAR_OFFHAND_LEFT_SPRITE = vanillaId("hud/hotbar_offhand_left");
    private static final Identifier HOTBAR_OFFHAND_RIGHT_SPRITE = vanillaId("hud/hotbar_offhand_right");
    private static final Identifier HOTBAR_ATTACK_INDICATOR_BACKGROUND_SPRITE =
            vanillaId("hud/hotbar_attack_indicator_background");
    private static final Identifier HOTBAR_ATTACK_INDICATOR_PROGRESS_SPRITE =
            vanillaId("hud/hotbar_attack_indicator_progress");
//#else
//$$     private static final ResourceLocation WIDGETS_LOCATION = vanillaId("textures/gui/widgets.png");
//$$     private static final ResourceLocation GUI_ICONS_LOCATION = vanillaId("textures/gui/icons.png");
//#endif

    private GuiCompat() {}

    public static Identifier vanillaId(String path) {
//#if MC >= 12100
        return Identifier.withDefaultNamespace(path);
//#else
//$$         return new ResourceLocation("minecraft", path);
//#endif
    }

    public static Component translatable(String key, Object... args) {
//#if MC >= 11900
        return args.length == 0 ? Component.translatable(key) : Component.translatable(key, args);
//#else
//$$         return args.length == 0 ? new TranslatableComponent(key) : new TranslatableComponent(key, args);
//#endif
    }

    public static Component literal(String text) {
//#if MC >= 11900
        return Component.literal(text);
//#else
//$$         return new TextComponent(text);
//#endif
    }

    public static Button buildButton(
            int x, int y, int width, int height, Component message, Button.OnPress onPress) {
//#if MC >= 12000
        return Button.builder(message, onPress).bounds(x, y, width, height).build();
//#else
//$$         return new Button(x, y, width, height, message, onPress);
//#endif
    }

    public static void setButtonPos(Button button, int x, int y) {
//#if MC >= 12000
        button.setX(x);
        button.setY(y);
//#else
//$$         button.x = x;
//$$         button.y = y;
//#endif
    }

    public static AttackIndicatorStatus attackIndicatorStatus(Minecraft mc) {
//#if MC >= 11900
        return mc.options.attackIndicator().get();
//#else
//$$         return mc.options.attackIndicator;
//#endif
    }

//#if MC >= 12000
    public static int guiWidth(Minecraft mc, GuiGraphicsExtractor graphics) {
        return graphics.guiWidth();
    }

    public static int guiHeight(Minecraft mc, GuiGraphicsExtractor graphics) {
        return graphics.guiHeight();
    }

    public static void pushPose(GuiGraphicsExtractor graphics) {
//#if MC >= 12106
        graphics.pose().pushMatrix();
//#else
//$$         graphics.pose().pushPose();
//#endif
    }

    public static void popPose(GuiGraphicsExtractor graphics) {
//#if MC >= 12106
        graphics.pose().popMatrix();
//#else
//$$         graphics.pose().popPose();
//#endif
    }

    public static void translate(GuiGraphicsExtractor graphics, float x, float y) {
//#if MC >= 12106
        graphics.pose().translate(x, y);
//#else
//$$         graphics.pose().translate(x, y, 0.0F);
//#endif
    }

    public static void scale(GuiGraphicsExtractor graphics, float sx, float sy) {
//#if MC >= 12106
        graphics.pose().scale(sx, sy);
//#else
//$$         graphics.pose().scale(sx, sy, 1.0F);
//#endif
    }

    public static void rotateZ(GuiGraphicsExtractor graphics, float radians) {
//#if MC >= 12106
        graphics.pose().rotate(radians);
//#else
//$$         graphics.pose().mulPose(Axis.ZP.rotation(radians));
//#endif
    }

    public static void beginSpriteBlend() {
//#if MC < 12102
//$$         RenderSystem.enableBlend();
//#endif
    }

    public static void endSpriteBlend() {
//#if MC < 12102
//$$         RenderSystem.disableBlend();
//#endif
    }

    public static void blitHotbar(GuiGraphicsExtractor graphics, int x, int y) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_SPRITE, x, y, 182, 22);
//#else
//$$         graphics.blit(WIDGETS_LOCATION, x, y, 0, 0, 182, 22);
//#endif
    }

    public static void blitHotbarSlice(GuiGraphicsExtractor graphics, int u, int x, int y, int width) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_SPRITE, 182, 22, u, 0, x, y, width, 22);
//#else
//$$         graphics.blit(WIDGETS_LOCATION, x, y, u, 0, width, 22);
//#endif
    }

    public static void blitHotbarSelection(GuiGraphicsExtractor graphics, int x, int y) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_SELECTION_SPRITE, x, y, 24, 23);
//#else
//$$         graphics.blit(WIDGETS_LOCATION, x, y, 0, 22, 24, 22);
//#endif
    }

    public static void blitOffhandLeft(GuiGraphicsExtractor graphics, int x, int y) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_OFFHAND_LEFT_SPRITE, x, y, 29, 24);
//#else
//$$         graphics.blit(WIDGETS_LOCATION, x, y, 24, 22, 29, 24);
//#endif
    }

    public static void blitOffhandRight(GuiGraphicsExtractor graphics, int x, int y) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_OFFHAND_RIGHT_SPRITE, x, y, 29, 24);
//#else
//$$         graphics.blit(WIDGETS_LOCATION, x, y, 53, 22, 29, 24);
//#endif
    }

    public static void blitAttackIndicatorBg(GuiGraphicsExtractor graphics, int x, int y) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_ATTACK_INDICATOR_BACKGROUND_SPRITE, x, y, 18, 18);
//#else
//$$         graphics.blit(GUI_ICONS_LOCATION, x, y, 0, 94, 18, 18);
//#endif
    }

    public static void blitAttackIndicatorProgress(GuiGraphicsExtractor graphics, int x, int y, int progress) {
//#if MC >= 12002
        blitSprite(graphics, HOTBAR_ATTACK_INDICATOR_PROGRESS_SPRITE, 18, 18, 0, 18 - progress, x, y + 18 - progress, 18, progress);
//#else
//$$         graphics.blit(GUI_ICONS_LOCATION, x, y + 18 - progress, 18, 112 - progress, 18, progress);
//#endif
    }

//#if MC >= 12002
    private static void blitSprite(
            GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width, int height) {
//#if MC >= 260400
//$$         graphics.blitSprite(GuiPipeline.TEXTURED, sprite, x, y, width, height);
//#elseif MC >= 12106
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
//#elseif MC >= 12102
//$$         graphics.blitSprite(RenderType::guiTextured, sprite, x, y, width, height);
//#else
//$$         graphics.blitSprite(sprite, x, y, width, height);
//#endif
    }

    private static void blitSprite(
            GuiGraphicsExtractor graphics,
            Identifier sprite,
            int texWidth,
            int texHeight,
            int u,
            int v,
            int x,
            int y,
            int width,
            int height) {
//#if MC >= 260400
//$$         graphics.blitSprite(GuiPipeline.TEXTURED, sprite, texWidth, texHeight, u, v, x, y, width, height);
//#elseif MC >= 12106
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, texWidth, texHeight, u, v, x, y, width, height);
//#elseif MC >= 12102
//$$         graphics.blitSprite(RenderType::guiTextured, sprite, texWidth, texHeight, u, v, x, y, width, height);
//#else
//$$         graphics.blitSprite(sprite, texWidth, texHeight, u, v, x, y, width, height);
//#endif
    }
//#endif

    public static void drawItem(
            GuiGraphicsExtractor graphics, Player player, ItemStack stack, int x, int y, int seed) {
//#if MC >= 260000
        graphics.item(player, stack, x, y, seed);
//#else
//$$         graphics.renderItem(player, stack, x, y, seed);
//#endif
    }

    public static void drawItemDecorations(
            GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {
//#if MC >= 260000
        graphics.itemDecorations(font, stack, x, y);
//#else
//$$         graphics.renderItemDecorations(font, stack, x, y);
//#endif
    }

    public static void drawText(
            GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
//#if MC >= 260000
        graphics.text(font, text, x, y, color);
//#else
//$$         graphics.drawString(font, text, x, y, color);
//#endif
    }

    public static void drawCenteredText(
            GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
//#if MC >= 260000
        graphics.centeredText(font, text, x, y, color);
//#else
//$$         graphics.drawCenteredString(font, text, x, y, color);
//#endif
    }

    public static void fill(
            GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0, y0, x1, y1, color);
    }

    public static void drawOutline(
            GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
//#if MC >= 260000
        graphics.outline(x, y, width, height, color);
//#else
//$$         graphics.renderOutline(x, y, width, height, color);
//#endif
    }

    public static void renderWidget(
            AbstractWidget widget, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
//#if MC >= 260400
//$$         widget.extractRenderState(graphics);
//#elseif MC >= 260000
        widget.extractRenderState(graphics, mouseX, mouseY, delta);
//#else
//$$         widget.render(graphics, mouseX, mouseY, delta);
//#endif
    }
//#else
//$$     public static int guiWidth(Minecraft mc, PoseStack graphics) {
//$$         return mc.getWindow().getGuiScaledWidth();
//$$     }
//$$
//$$     public static int guiHeight(Minecraft mc, PoseStack graphics) {
//$$         return mc.getWindow().getGuiScaledHeight();
//$$     }
//$$
//$$     public static void pushPose(PoseStack graphics) {
//$$         graphics.pushPose();
//$$     }
//$$
//$$     public static void popPose(PoseStack graphics) {
//$$         graphics.popPose();
//$$     }
//$$
//$$     public static void translate(PoseStack graphics, float x, float y) {
//$$         graphics.translate(x, y, 0.0D);
//$$     }
//$$
//$$     public static void scale(PoseStack graphics, float sx, float sy) {
//$$         graphics.scale(sx, sy, 1.0F);
//$$     }
//$$
//$$     public static void rotateZ(PoseStack graphics, float radians) {
//$$         graphics.mulPose(Vector3f.ZP.rotation(radians));
//$$     }
//$$
//$$     public static void beginSpriteBlend() {
//$$         RenderSystem.enableBlend();
//$$         RenderSystem.defaultBlendFunc();
//$$     }
//$$
//$$     public static void endSpriteBlend() {
//$$         RenderSystem.disableBlend();
//$$     }
//$$
//$$     private static void blitTexture(
//$$             PoseStack graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
//$$         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
//$$         RenderSystem.setShader(GameRenderer::getPositionTexShader);
//$$         RenderSystem.setShaderTexture(0, texture);
//$$         GuiComponent.blit(graphics, x, y, (float) u, (float) v, width, height, 256, 256);
//$$     }
//$$
//$$     public static void blitHotbar(PoseStack graphics, int x, int y) {
//$$         blitTexture(graphics, WIDGETS_LOCATION, x, y, 0, 0, 182, 22);
//$$     }
//$$
//$$     public static void blitHotbarSlice(PoseStack graphics, int u, int x, int y, int width) {
//$$         blitTexture(graphics, WIDGETS_LOCATION, x, y, u, 0, width, 22);
//$$     }
//$$
//$$     public static void blitHotbarSelection(PoseStack graphics, int x, int y) {
//$$         blitTexture(graphics, WIDGETS_LOCATION, x, y, 0, 22, 24, 22);
//$$     }
//$$
//$$     public static void blitOffhandLeft(PoseStack graphics, int x, int y) {
//$$         blitTexture(graphics, WIDGETS_LOCATION, x, y, 24, 22, 29, 24);
//$$     }
//$$
//$$     public static void blitOffhandRight(PoseStack graphics, int x, int y) {
//$$         blitTexture(graphics, WIDGETS_LOCATION, x, y, 53, 22, 29, 24);
//$$     }
//$$
//$$     public static void blitAttackIndicatorBg(PoseStack graphics, int x, int y) {
//$$         blitTexture(graphics, GUI_ICONS_LOCATION, x, y, 0, 94, 18, 18);
//$$     }
//$$
//$$     public static void blitAttackIndicatorProgress(PoseStack graphics, int x, int y, int progress) {
//$$         blitTexture(graphics, GUI_ICONS_LOCATION, x, y + 18 - progress, 18, 112 - progress, 18, progress);
//$$     }
//$$
//$$     public static void drawItem(
//$$             PoseStack graphics, Player player, ItemStack stack, int x, int y, int seed) {
//$$         PoseStack modelView = RenderSystem.getModelViewStack();
//$$         modelView.pushPose();
//$$         modelView.mulPoseMatrix(graphics.last().pose());
//$$         RenderSystem.applyModelViewMatrix();
//$$         try {
//$$             Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(player, stack, x, y, seed);
//$$         } finally {
//$$             modelView.popPose();
//$$             RenderSystem.applyModelViewMatrix();
//$$         }
//$$     }
//$$
//$$     public static void drawItemDecorations(
//$$             PoseStack graphics, Font font, ItemStack stack, int x, int y) {
//$$         PoseStack modelView = RenderSystem.getModelViewStack();
//$$         modelView.pushPose();
//$$         modelView.mulPoseMatrix(graphics.last().pose());
//$$         RenderSystem.applyModelViewMatrix();
//$$         try {
//$$             Minecraft.getInstance().getItemRenderer().renderGuiItemDecorations(font, stack, x, y);
//$$         } finally {
//$$             modelView.popPose();
//$$             RenderSystem.applyModelViewMatrix();
//$$         }
//$$     }
//$$
//$$     public static void drawText(
//$$             PoseStack graphics, Font font, Component text, int x, int y, int color) {
//$$         GuiComponent.drawString(graphics, font, text, x, y, color);
//$$     }
//$$
//$$     public static void drawCenteredText(
//$$             PoseStack graphics, Font font, Component text, int x, int y, int color) {
//$$         GuiComponent.drawCenteredString(graphics, font, text, x, y, color);
//$$     }
//$$
//$$     public static void fill(
//$$             PoseStack graphics, int x0, int y0, int x1, int y1, int color) {
//$$         GuiComponent.fill(graphics, x0, y0, x1, y1, color);
//$$     }
//$$
//$$     public static void drawOutline(
//$$             PoseStack graphics, int x, int y, int width, int height, int color) {
//$$         if (width <= 0 || height <= 0) {
//$$             return;
//$$         }
//$$         GuiComponent.fill(graphics, x, y, x + width, y + 1, color);
//$$         GuiComponent.fill(graphics, x, y + height - 1, x + width, y + height, color);
//$$         GuiComponent.fill(graphics, x, y + 1, x + 1, y + height - 1, color);
//$$         GuiComponent.fill(graphics, x + width - 1, y + 1, x + width, y + height - 1, color);
//$$     }
//$$
//$$     public static void renderWidget(
//$$             AbstractWidget widget, PoseStack graphics, int mouseX, int mouseY, float delta) {
//$$         widget.render(graphics, mouseX, mouseY, delta);
//$$     }
//$$
//$$     public static boolean hasShiftDown() {
//$$         return net.minecraft.client.gui.screens.Screen.hasShiftDown();
//$$     }
//#endif

//#if MC >= 12100
    public static float partialTick(DeltaTracker deltaTracker) {
        return deltaTracker.getGameTimeDeltaPartialTick(false);
    }
//#endif

    public static boolean hasControlDown(Minecraft mc) {
//#if MC >= 12109
        return mc.hasControlDown();
//#else
//$$         return Screen.hasControlDown();
//#endif
    }

    public static void sendOverlay(LocalPlayer player, Component message) {
        if (player == null) {
            return;
        }
//#if MC >= 260000
        player.sendOverlayMessage(message);
//#else
//$$         player.displayClientMessage(message, true);
//#endif
    }

    public static int selectedSlot(Inventory inventory) {
//#if MC >= 12105
        return inventory.getSelectedSlot();
//#else
//$$         return inventory.selected;
//#endif
    }

    public static void setSelectedSlot(Inventory inventory, int slot) {
//#if MC >= 12105
        inventory.setSelectedSlot(slot);
//#else
//$$         inventory.selected = slot;
//#endif
    }

    public static void swapSlot(
            Minecraft mc, int containerId, int screenSlot, int hotbarSlot, Player player) {
//#if MC >= 260000
        mc.gameMode.handleContainerInput(containerId, screenSlot, hotbarSlot, ContainerInput.SWAP, player);
//#else
//$$         mc.gameMode.handleInventoryMouseClick(containerId, screenSlot, hotbarSlot, ClickType.SWAP, player);
//#endif
    }

    public static boolean hasInfiniteMaterials(Player player) {
//#if MC >= 12005
        return player.hasInfiniteMaterials();
//#else
//$$         return player.getAbilities().instabuild;
//#endif
    }

    public static boolean isSameItemSameData(ItemStack first, ItemStack second) {
//#if MC >= 12005
        return ItemStack.isSameItemSameComponents(first, second);
//#else
//$$         return ItemStack.isSameItemSameTags(first, second);
//#endif
    }

    public static ItemStack cloneBlockItem(Level level, BlockPos pos, BlockState state) {
//#if MC >= 12104
        return state.getCloneItemStack(level, pos, false);
//#else
//$$         return state.getBlock().getCloneItemStack(level, pos, state);
//#endif
    }
}
