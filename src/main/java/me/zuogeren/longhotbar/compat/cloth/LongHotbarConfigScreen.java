package me.zuogeren.longhotbar.compat.cloth;

//#if MC < 12000
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.IntConsumer;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.TooltipListEntry;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.hotbar.HotbarClientSortCompatMode;
import me.zuogeren.longhotbar.hotbar.HotbarClientSortScope;
import me.zuogeren.longhotbar.hotbar.HotbarLayoutMode;
import me.zuogeren.longhotbar.hotbar.HotbarRowType;
import me.zuogeren.longhotbar.hotbar.HotbarSwitchMode;
import me.zuogeren.longhotbar.hotbar.HotbarVerticalDirection;
import me.zuogeren.longhotbar.ui.HotbarLayoutEditorScreen;
import me.zuogeren.longhotbar.util.ClientScreens;
import me.zuogeren.longhotbar.util.GuiCompat;
import net.minecraft.client.Minecraft;
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
//#if MC >= 260400
//$$ import net.minecraft.client.gui.narration.NarrationTrigger;
//#endif
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 基于 Cloth Config 的图形化配置界面（仅在检测到 Cloth Config 时按需加载）。 */
public final class LongHotbarConfigScreen {
    private LongHotbarConfigScreen() {}

    public static Screen create(Screen parent) {
        return create(parent, 0);
    }

    private static Screen create(Screen parent, int initialCategoryIndex) {
        LongHotbarConfig config = LongHotbarMod.config();
        LongHotbarConfig defaults = new LongHotbarConfig();
        boolean[] nextEnabled = new boolean[] {config.enabled};
        HotbarSwitchMode previousSwitchMode = config.switchMode;

        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(GuiCompat.translatable("config.long-hotbar.title"));

        builder.setSavingRunnable(() -> {
            config.save();
            if (previousSwitchMode != config.switchMode && LongHotbarMod.controller() != null) {
                LongHotbarMod.controller().onSwitchModeChanged();
            }
            LongHotbarMod.setEnabled(nextEnabled[0]);
        });

        ConfigEntryBuilder entryBuilder = builder.entryBuilder();

        buildGeneralCategory(builder, entryBuilder, config, defaults, nextEnabled);
        buildBehaviorCategory(builder, entryBuilder, config, defaults);
        buildLayoutCategory(builder, entryBuilder, config, defaults, parent);

        Screen built = builder.build();
        if (built instanceof AbstractConfigScreen configScreen && initialCategoryIndex > 0) {
            configScreen.selectedCategoryIndex = initialCategoryIndex;
        }
        return built;
    }

    private static void buildGeneralCategory(
            ConfigBuilder builder,
            ConfigEntryBuilder entryBuilder,
            LongHotbarConfig config,
            LongHotbarConfig defaults,
            boolean[] nextEnabled) {
        ConfigCategory category = builder.getOrCreateCategory(
                GuiCompat.translatable("config.long-hotbar.category.general"));

        category.addEntry(entryBuilder
                .startBooleanToggle(GuiCompat.translatable("config.long-hotbar.option.enabled"), nextEnabled[0])
                .setDefaultValue(defaults.enabled)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.enabled.tooltip"))
                .setSaveConsumer(value -> nextEnabled[0] = value)
                .build());

        category.addEntry(entryBuilder
                .startEnumSelector(
                        GuiCompat.translatable("config.long-hotbar.option.layout_mode"),
                        HotbarLayoutMode.class,
                        config.layoutMode)
                .setDefaultValue(defaults.layoutMode)
                .setEnumNameProvider(value -> enumLabel("layout_mode", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.layout_mode.tooltip"))
                .setSaveConsumer(value -> config.layoutMode = value)
                .build());

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.show_bottom_row"),
                        config.showBottomRow)
                .setDefaultValue(defaults.showBottomRow)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.show_bottom_row.tooltip"))
                .setSaveConsumer(value -> config.showBottomRow = value)
                .build());

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.show_middle_row"),
                        config.showMiddleRow)
                .setDefaultValue(defaults.showMiddleRow)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.show_middle_row.tooltip"))
                .setSaveConsumer(value -> config.showMiddleRow = value)
                .build());

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.show_top_row"),
                        config.showTopRow)
                .setDefaultValue(defaults.showTopRow)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.show_top_row.tooltip"))
                .setSaveConsumer(value -> config.showTopRow = value)
                .build());
    }

    private static void buildBehaviorCategory(
            ConfigBuilder builder,
            ConfigEntryBuilder entryBuilder,
            LongHotbarConfig config,
            LongHotbarConfig defaults) {
        ConfigCategory category = builder.getOrCreateCategory(
                GuiCompat.translatable("config.long-hotbar.category.behavior"));

        category.addEntry(entryBuilder
                .startEnumSelector(
                        GuiCompat.translatable("config.long-hotbar.option.switch_mode"),
                        HotbarSwitchMode.class,
                        config.switchMode)
                .setDefaultValue(defaults.switchMode)
                .setEnumNameProvider(value -> enumLabel("switch_mode", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.switch_mode.tooltip"))
                .setSaveConsumer(value -> config.switchMode = value)
                .build());

        category.addEntry(entryBuilder
                .startEnumSelector(
                        GuiCompat.translatable("config.long-hotbar.option.vertical_direction"),
                        HotbarVerticalDirection.class,
                        config.verticalDirection)
                .setDefaultValue(defaults.verticalDirection)
                .setEnumNameProvider(value -> enumLabel("vertical_direction", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.vertical_direction.tooltip"))
                .setSaveConsumer(value -> config.verticalDirection = value)
                .build());

        category.addEntry(entryBuilder
                .startIntSlider(
                        GuiCompat.translatable("config.long-hotbar.option.debounce_ms"),
                        config.debounceMs,
                        0,
                        500)
                .setDefaultValue(defaults.debounceMs)
                .setTextGetter(value -> GuiCompat.translatable("config.long-hotbar.unit.ms", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.debounce_ms.tooltip"))
                .setSaveConsumer(value -> config.debounceMs = value)
                .build());

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.instant_visual_held_item"),
                        config.instantVisualHeldItem)
                .setDefaultValue(defaults.instantVisualHeldItem)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.instant_visual_held_item.tooltip"))
                .setSaveConsumer(value -> config.instantVisualHeldItem = value)
                .build());

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.number_keys_return_first_bar"),
                        config.numberKeysReturnFirstBar)
                .setDefaultValue(defaults.numberKeysReturnFirstBar)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.number_keys_return_first_bar.tooltip"))
                .setSaveConsumer(value -> config.numberKeysReturnFirstBar = value)
                .build());

        category.addEntry(entryBuilder
                .startIntSlider(
                        GuiCompat.translatable("config.long-hotbar.option.boost_scroll_step"),
                        config.boostScrollStep,
                        1,
                        18)
                .setDefaultValue(defaults.boostScrollStep)
                .setTextGetter(value -> GuiCompat.translatable("config.long-hotbar.unit.slots", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.boost_scroll_step.tooltip"))
                .setSaveConsumer(value -> config.boostScrollStep = value)
                .build());

        category.addEntry(entryBuilder
                .startEnumSelector(
                        GuiCompat.translatable("config.long-hotbar.option.clientsort_compat_mode"),
                        HotbarClientSortCompatMode.class,
                        config.clientSortCompatMode)
                .setDefaultValue(defaults.clientSortCompatMode)
                .setEnumNameProvider(value -> enumLabel("clientsort_compat_mode", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.clientsort_compat_mode.tooltip"))
                .setSaveConsumer(value -> config.clientSortCompatMode = value)
                .build());

        category.addEntry(entryBuilder
                .startEnumSelector(
                        GuiCompat.translatable("config.long-hotbar.option.clientsort_hotbar_scope"),
                        HotbarClientSortScope.class,
                        config.clientSortHotbarScope)
                .setDefaultValue(defaults.clientSortHotbarScope)
                .setEnumNameProvider(value -> enumLabel("clientsort_hotbar_scope", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.clientsort_hotbar_scope.tooltip"))
                .setSaveConsumer(value -> config.clientSortHotbarScope = value)
                .build());

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.clientsort_reorder_after_sort"),
                        config.clientSortReorderAfterSort)
                .setDefaultValue(defaults.clientSortReorderAfterSort)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.clientsort_reorder_after_sort.tooltip"))
                .setSaveConsumer(value -> config.clientSortReorderAfterSort = value)
                .build());
    }

    private static void buildLayoutCategory(
            ConfigBuilder builder,
            ConfigEntryBuilder entryBuilder,
            LongHotbarConfig config,
            LongHotbarConfig defaults,
            Screen grandParent) {
        ConfigCategory category = builder.getOrCreateCategory(
                GuiCompat.translatable("config.long-hotbar.category.layout"));

        category.addEntry(new OpenLayoutEditorEntry(grandParent));

        category.addEntry(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.auto_fit_width"),
                        config.autoFitWidth)
                .setDefaultValue(defaults.autoFitWidth)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.auto_fit_width.tooltip"))
                .setSaveConsumer(value -> config.autoFitWidth = value)
                .build());

        category.addEntry(entryBuilder
                .startDoubleField(
                        GuiCompat.translatable("config.long-hotbar.option.scaling"),
                        config.scaling)
                .setDefaultValue(defaults.scaling)
                .setMin(0.5D)
                .setMax(2.0D)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.scaling.tooltip"))
                .setSaveConsumer(value -> config.scaling = value)
                .build());

        category.addEntry(entryBuilder
                .startIntField(
                        GuiCompat.translatable("config.long-hotbar.option.offset_x"),
                        config.offsetX)
                .setDefaultValue(defaults.offsetX)
                .setMin(-1000)
                .setMax(1000)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.offset_x.tooltip"))
                .setSaveConsumer(value -> config.offsetX = value)
                .build());

        category.addEntry(entryBuilder
                .startIntField(
                        GuiCompat.translatable("config.long-hotbar.option.offset_y"),
                        config.offsetY)
                .setDefaultValue(defaults.offsetY)
                .setMin(-1000)
                .setMax(1000)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.offset_y.tooltip"))
                .setSaveConsumer(value -> config.offsetY = value)
                .build());

        category.addEntry(entryBuilder
                .startIntSlider(
                        GuiCompat.translatable("config.long-hotbar.option.vertical_row_gap"),
                        config.verticalRowGap,
                        0,
                        8)
                .setDefaultValue(defaults.verticalRowGap)
                .setTextGetter(value -> GuiCompat.translatable("config.long-hotbar.unit.px", value))
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.vertical_row_gap.tooltip"))
                .setSaveConsumer(value -> config.verticalRowGap = value)
                .build());

        SubCategoryBuilder customSub = entryBuilder
                .startSubCategory(GuiCompat.translatable("config.long-hotbar.subcategory.custom_positions"))
                .setExpanded(config.layoutMode == HotbarLayoutMode.CUSTOM)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.subcategory.custom_positions.tooltip"));

        customSub.add(entryBuilder
                .startBooleanToggle(
                        GuiCompat.translatable("config.long-hotbar.option.custom_rotate_items"),
                        config.customRotateItems)
                .setDefaultValue(defaults.customRotateItems)
                .setTooltip(GuiCompat.translatable("config.long-hotbar.option.custom_rotate_items.tooltip"))
                .setSaveConsumer(value -> config.customRotateItems = value)
                .build());

        addCustomRowFields(entryBuilder, customSub, config, defaults, HotbarRowType.HOTBAR, "hotbar");
        addCustomRowFields(entryBuilder, customSub, config, defaults, HotbarRowType.BACKPACK_BOTTOM, "bottom");
        addCustomRowFields(entryBuilder, customSub, config, defaults, HotbarRowType.BACKPACK_MIDDLE, "middle");
        addCustomRowFields(entryBuilder, customSub, config, defaults, HotbarRowType.BACKPACK_TOP, "top");
        addCustomCoordField(
                entryBuilder,
                customSub,
                "config.long-hotbar.option.custom_offhand_x",
                config.customOffhandX,
                defaults.customOffhandX,
                val -> config.customOffhandX = val);
        addCustomCoordField(
                entryBuilder,
                customSub,
                "config.long-hotbar.option.custom_offhand_y",
                config.customOffhandY,
                defaults.customOffhandY,
                val -> config.customOffhandY = val);
        addCustomAngleField(
                entryBuilder,
                customSub,
                "config.long-hotbar.option.custom_offhand_angle",
                config.customOffhandAngle,
                defaults.customOffhandAngle,
                val -> config.customOffhandAngle = LongHotbarConfig.normalizeAngle(val));
        category.addEntry(customSub.build());
    }

    private static void addCustomRowFields(
            ConfigEntryBuilder entryBuilder,
            SubCategoryBuilder sub,
            LongHotbarConfig config,
            LongHotbarConfig defaults,
            HotbarRowType row,
            String key) {
        addCustomCoordField(
                entryBuilder,
                sub,
                "config.long-hotbar.option.custom_" + key + "_x",
                config.customRowX(row),
                defaults.customRowX(row),
                val -> config.setCustomRowPosition(row, val, config.customRowY(row)));
        addCustomCoordField(
                entryBuilder,
                sub,
                "config.long-hotbar.option.custom_" + key + "_y",
                config.customRowY(row),
                defaults.customRowY(row),
                val -> config.setCustomRowPosition(row, config.customRowX(row), val));
        addCustomAngleField(
                entryBuilder,
                sub,
                "config.long-hotbar.option.custom_" + key + "_angle",
                config.customRowAngle(row),
                defaults.customRowAngle(row),
                val -> config.setCustomRowAngle(row, val));
    }

    private static void addCustomCoordField(
            ConfigEntryBuilder entryBuilder,
            SubCategoryBuilder sub,
            String translationKey,
            int currentValue,
            int defaultValue,
            IntConsumer saver) {
        sub.add(entryBuilder
                .startIntField(GuiCompat.translatable(translationKey), currentValue)
                .setDefaultValue(defaultValue)
                .setMin(-2000)
                .setMax(2000)
                .setSaveConsumer(saver::accept)
                .build());
    }

    private static void addCustomAngleField(
            ConfigEntryBuilder entryBuilder,
            SubCategoryBuilder sub,
            String translationKey,
            int currentValue,
            int defaultValue,
            IntConsumer saver) {
        sub.add(entryBuilder
                .startIntField(GuiCompat.translatable(translationKey), currentValue)
                .setDefaultValue(defaultValue)
                .setMin(-360)
                .setMax(360)
                .setSaveConsumer(saver::accept)
                .build());
    }

    private static Component enumLabel(String optionKey, Enum<?> value) {
        return GuiCompat.translatable(
                "config.long-hotbar.enum." + optionKey + "." + value.name().toLowerCase(Locale.ROOT));
    }

    /** 在 Cloth Config 列表内渲染“打开可视化拖拽布局”按钮的自定义条目。 */
    private static final class OpenLayoutEditorEntry extends TooltipListEntry<Void> {
        private static final int BUTTON_WIDTH = 150;
        private static final int BUTTON_HEIGHT = 20;

        private final Button button;

        private OpenLayoutEditorEntry(Screen grandParent) {
            super(
                    GuiCompat.translatable("config.long-hotbar.option.open_layout_editor"),
                    () -> Optional.of(new Component[] {
                        GuiCompat.translatable("config.long-hotbar.option.open_layout_editor.tooltip")
                    }));
            this.button = GuiCompat.buildButton(
                    0,
                    0,
                    BUTTON_WIDTH,
                    BUTTON_HEIGHT,
                    GuiCompat.translatable("config.long-hotbar.option.open_layout_editor.button"),
                    btn -> openEditor(grandParent));
        }

        private void openEditor(Screen grandParent) {
            AbstractConfigScreen configScreen = getConfigScreen();
            int categoryIdx = configScreen != null ? configScreen.selectedCategoryIndex : 0;
            if (configScreen != null) {
                configScreen.saveAll(false);
            }
            Minecraft mc = Minecraft.getInstance();
            ClientScreens.setScreen(
                    mc,
                    new HotbarLayoutEditorScreen(
                            configScreen, () -> LongHotbarConfigScreen.create(grandParent, categoryIdx)));
        }

        @Override
        public boolean isEdited() {
            return false;
        }

        @Override
        public Void getValue() {
            return null;
        }

        @Override
        public Optional<Void> getDefaultValue() {
            return Optional.empty();
        }

//#if MC >= 260400
//$$         @Override
//$$         public void extractRenderState(
//$$                 GuiGraphicsExtractor graphics,
//$$                 int index,
//$$                 int y,
//$$                 int x,
//$$                 int entryWidth,
//$$                 int entryHeight,
//$$                 boolean isHovered) {
//$$             super.extractRenderState(graphics, index, y, x, entryWidth, entryHeight, isHovered);
//$$             drawEntry(graphics, y, x, entryWidth, graphics.mouseX(), graphics.mouseY(), 0.0F);
//$$         }
//#elseif MC >= 260000
        @Override
        public void extractRenderState(
                GuiGraphicsExtractor graphics,
                int index,
                int y,
                int x,
                int entryWidth,
                int entryHeight,
                int mouseX,
                int mouseY,
                boolean isHovered,
                float delta) {
            super.extractRenderState(graphics, index, y, x, entryWidth, entryHeight, mouseX, mouseY, isHovered, delta);
            drawEntry(graphics, y, x, entryWidth, mouseX, mouseY, delta);
        }
//#elseif MC >= 12000
//$$         @Override
//$$         public void render(
//$$                 GuiGraphics graphics,
//$$                 int index,
//$$                 int y,
//$$                 int x,
//$$                 int entryWidth,
//$$                 int entryHeight,
//$$                 int mouseX,
//$$                 int mouseY,
//$$                 boolean isHovered,
//$$                 float delta) {
//$$             super.render(graphics, index, y, x, entryWidth, entryHeight, mouseX, mouseY, isHovered, delta);
//$$             drawEntry(graphics, y, x, entryWidth, mouseX, mouseY, delta);
//$$         }
//#else
//$$         @Override
//$$         public void render(
//$$                 PoseStack graphics,
//$$                 int index,
//$$                 int y,
//$$                 int x,
//$$                 int entryWidth,
//$$                 int entryHeight,
//$$                 int mouseX,
//$$                 int mouseY,
//$$                 boolean isHovered,
//$$                 float delta) {
//$$             super.render(graphics, index, y, x, entryWidth, entryHeight, mouseX, mouseY, isHovered, delta);
//$$             drawEntry(graphics, y, x, entryWidth, mouseX, mouseY, delta);
//$$         }
//#endif

        private void drawEntry(
//#if MC >= 12000
                GuiGraphicsExtractor graphics,
//#else
//$$                 PoseStack graphics,
//#endif
                int y,
                int x,
                int entryWidth,
                int mouseX,
                int mouseY,
                float delta) {
            Minecraft mc = Minecraft.getInstance();
            GuiCompat.drawText(graphics, mc.font, getDisplayedFieldName(), x, y + 6, getPreferredTextColor());
            button.active = isEditable();
            GuiCompat.setButtonPos(button, x + entryWidth - BUTTON_WIDTH, y);
            GuiCompat.renderWidget(button, graphics, mouseX, mouseY, delta);
        }

//#if MC >= 260400
//$$         @Override
//$$         public NarrationPriority narrationPriority(NarrationTrigger trigger) {
//$$             return button.narrationPriority(trigger);
//$$         }
//#endif

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(button);
        }
    }
}
