package me.zuogeren.longhotbar.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import me.zuogeren.longhotbar.hotbar.HotbarClientSortCompatMode;
import me.zuogeren.longhotbar.hotbar.HotbarClientSortScope;
import me.zuogeren.longhotbar.hotbar.HotbarLayoutMode;
import me.zuogeren.longhotbar.hotbar.HotbarRowType;
import me.zuogeren.longhotbar.hotbar.HotbarSwitchMode;
import me.zuogeren.longhotbar.hotbar.HotbarVerticalDirection;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** LongHotbar 独立 JSON 配置（保存在 config/long-hotbar.json）。 */
public final class LongHotbarConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("LongHotbar");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("long-hotbar.json");

    public boolean enabled = true;
    public HotbarLayoutMode layoutMode = HotbarLayoutMode.HORIZONTAL;
    public HotbarVerticalDirection verticalDirection = HotbarVerticalDirection.TOP_TO_BOTTOM;
    public boolean showBottomRow = true;
    public boolean showMiddleRow = false;
    public boolean showTopRow = false;
    public HotbarSwitchMode switchMode = HotbarSwitchMode.ROW_SWAP;
    public int debounceMs = 100;
    public boolean instantVisualHeldItem = false;
    public HotbarClientSortCompatMode clientSortCompatMode = HotbarClientSortCompatMode.SLOT_MAPPING;
    public HotbarClientSortScope clientSortHotbarScope = HotbarClientSortScope.FIRST_BAR_ONLY;
    public boolean clientSortReorderAfterSort = true;
    public boolean numberKeysReturnFirstBar = true;
    public int boostScrollStep = 3;
    public boolean autoFitWidth = true;
    public double scaling = 1.0D;
    public int offsetX = 0;
    public int offsetY = 0;
    public int verticalRowGap = 0;
    public int customHotbarX = 0;
    public int customHotbarY = 0;
    public int customBottomRowX = 0;
    public int customBottomRowY = -22;
    public int customMiddleRowX = 0;
    public int customMiddleRowY = -44;
    public int customTopRowX = 0;
    public int customTopRowY = -66;
    public int customOffhandX = -109;
    public int customOffhandY = 0;
    public int customHotbarAngle = 0;
    public int customBottomRowAngle = 0;
    public int customMiddleRowAngle = 0;
    public int customTopRowAngle = 0;
    public int customOffhandAngle = 0;
    public boolean customRotateItems = false;
    public boolean editorSnapEnabled = true;

    public static LongHotbarConfig load() {
        LongHotbarConfig config = null;
        if (Files.isRegularFile(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                config = GSON.fromJson(reader, LongHotbarConfig.class);
            } catch (Exception e) {
                LOGGER.warn("Failed to read config {}, falling back to defaults", CONFIG_PATH, e);
            }
        }
        if (config == null) {
            config = new LongHotbarConfig();
        }
        config.sanitize();
        config.save();
        return config;
    }

    public void sanitize() {
        if (layoutMode == null) {
            layoutMode = HotbarLayoutMode.HORIZONTAL;
        }
        if (verticalDirection == null) {
            verticalDirection = HotbarVerticalDirection.TOP_TO_BOTTOM;
        }
        if (switchMode == null) {
            switchMode = HotbarSwitchMode.ROW_SWAP;
        }
        if (clientSortCompatMode == null) {
            clientSortCompatMode = HotbarClientSortCompatMode.SLOT_MAPPING;
        }
        if (clientSortHotbarScope == null) {
            clientSortHotbarScope = HotbarClientSortScope.FIRST_BAR_ONLY;
        }
        debounceMs = clampInt(debounceMs, 0, 500);
        boostScrollStep = clampInt(boostScrollStep, 1, 18);
        if (!Double.isFinite(scaling)) {
            scaling = 1.0D;
        } else {
            scaling = Math.max(0.5D, Math.min(2.0D, scaling));
        }
        offsetX = clampInt(offsetX, -1000, 1000);
        offsetY = clampInt(offsetY, -1000, 1000);
        verticalRowGap = clampInt(verticalRowGap, 0, 8);
        customHotbarX = clampInt(customHotbarX, -2000, 2000);
        customHotbarY = clampInt(customHotbarY, -2000, 2000);
        customBottomRowX = clampInt(customBottomRowX, -2000, 2000);
        customBottomRowY = clampInt(customBottomRowY, -2000, 2000);
        customMiddleRowX = clampInt(customMiddleRowX, -2000, 2000);
        customMiddleRowY = clampInt(customMiddleRowY, -2000, 2000);
        customTopRowX = clampInt(customTopRowX, -2000, 2000);
        customTopRowY = clampInt(customTopRowY, -2000, 2000);
        customOffhandX = clampInt(customOffhandX, -2000, 2000);
        customOffhandY = clampInt(customOffhandY, -2000, 2000);
        customHotbarAngle = normalizeAngle(customHotbarAngle);
        customBottomRowAngle = normalizeAngle(customBottomRowAngle);
        customMiddleRowAngle = normalizeAngle(customMiddleRowAngle);
        customTopRowAngle = normalizeAngle(customTopRowAngle);
        customOffhandAngle = normalizeAngle(customOffhandAngle);
    }

    public int customRowX(HotbarRowType row) {
        return switch (row) {
            case HOTBAR -> customHotbarX;
            case BACKPACK_BOTTOM -> customBottomRowX;
            case BACKPACK_MIDDLE -> customMiddleRowX;
            case BACKPACK_TOP -> customTopRowX;
        };
    }

    public int customRowY(HotbarRowType row) {
        return switch (row) {
            case HOTBAR -> customHotbarY;
            case BACKPACK_BOTTOM -> customBottomRowY;
            case BACKPACK_MIDDLE -> customMiddleRowY;
            case BACKPACK_TOP -> customTopRowY;
        };
    }

    public void setCustomRowPosition(HotbarRowType row, int x, int y) {
        int clampedX = clampInt(x, -2000, 2000);
        int clampedY = clampInt(y, -2000, 2000);
        switch (row) {
            case HOTBAR -> {
                customHotbarX = clampedX;
                customHotbarY = clampedY;
            }
            case BACKPACK_BOTTOM -> {
                customBottomRowX = clampedX;
                customBottomRowY = clampedY;
            }
            case BACKPACK_MIDDLE -> {
                customMiddleRowX = clampedX;
                customMiddleRowY = clampedY;
            }
            case BACKPACK_TOP -> {
                customTopRowX = clampedX;
                customTopRowY = clampedY;
            }
        }
    }

    public void resetCustomRowPositions() {
        customHotbarX = 0;
        customHotbarY = 0;
        customBottomRowX = 0;
        customBottomRowY = -22;
        customMiddleRowX = 0;
        customMiddleRowY = -44;
        customTopRowX = 0;
        customTopRowY = -66;
        customOffhandX = -109;
        customOffhandY = 0;
        customHotbarAngle = 0;
        customBottomRowAngle = 0;
        customMiddleRowAngle = 0;
        customTopRowAngle = 0;
        customOffhandAngle = 0;
    }

    public int customRowAngle(HotbarRowType row) {
        return switch (row) {
            case HOTBAR -> customHotbarAngle;
            case BACKPACK_BOTTOM -> customBottomRowAngle;
            case BACKPACK_MIDDLE -> customMiddleRowAngle;
            case BACKPACK_TOP -> customTopRowAngle;
        };
    }

    public void setCustomRowAngle(HotbarRowType row, int angle) {
        int normalized = normalizeAngle(angle);
        switch (row) {
            case HOTBAR -> customHotbarAngle = normalized;
            case BACKPACK_BOTTOM -> customBottomRowAngle = normalized;
            case BACKPACK_MIDDLE -> customMiddleRowAngle = normalized;
            case BACKPACK_TOP -> customTopRowAngle = normalized;
        }
    }

    public static int normalizeAngle(int angle) {
        return Math.floorMod(angle, 360);
    }

    public void save() {
        sanitize();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            LOGGER.warn("Failed to save config {}", CONFIG_PATH, e);
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
