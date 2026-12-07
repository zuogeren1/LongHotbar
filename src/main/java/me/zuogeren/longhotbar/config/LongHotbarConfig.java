package me.zuogeren.longhotbar.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import me.zuogeren.longhotbar.hotbar.HotbarLayoutMode;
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

    public boolean enabled = false;
    public HotbarLayoutMode layoutMode = HotbarLayoutMode.VERTICAL;
    public HotbarVerticalDirection verticalDirection = HotbarVerticalDirection.TOP_TO_BOTTOM;
    public boolean showBottomRow = true;
    public boolean showMiddleRow = false;
    public boolean showTopRow = false;
    public HotbarSwitchMode switchMode = HotbarSwitchMode.ROW_SWAP;
    public int debounceMs = 100;
    public boolean numberKeysReturnFirstBar = true;
    public boolean autoFitWidth = true;
    public double scaling = 1.0D;
    public int offsetX = 0;
    public int offsetY = 0;
    public int verticalRowGap = 0;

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
            layoutMode = HotbarLayoutMode.VERTICAL;
        }
        if (verticalDirection == null) {
            verticalDirection = HotbarVerticalDirection.TOP_TO_BOTTOM;
        }
        if (switchMode == null) {
            switchMode = HotbarSwitchMode.ROW_SWAP;
        }
        debounceMs = clampInt(debounceMs, 0, 500);
        if (!Double.isFinite(scaling)) {
            scaling = 1.0D;
        } else {
            scaling = Math.max(0.5D, Math.min(2.0D, scaling));
        }
        offsetX = clampInt(offsetX, -1000, 1000);
        offsetY = clampInt(offsetY, -1000, 1000);
        verticalRowGap = clampInt(verticalRowGap, 0, 8);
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
