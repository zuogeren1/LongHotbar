package me.zuogeren.longhotbar.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取按键未消费点击计数，避免快速点按时遗漏防抖换手包冲刷。 */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("clickCount")
    int longHotbar$getClickCount();
}
