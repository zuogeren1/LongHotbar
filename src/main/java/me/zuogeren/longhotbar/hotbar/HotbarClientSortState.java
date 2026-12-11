package me.zuogeren.longhotbar.hotbar;

import java.lang.reflect.Field;
import net.minecraft.world.inventory.Slot;

/** 通过缓存反射读取 ClientSort 运行态字段（避免编译期强依赖 ClientSort Jar）。 */
final class HotbarClientSortState {
    private static boolean lookupAttempted = false;
    private static Field operatingClientField;
    private static Field originSlotField;

    private HotbarClientSortState() {}

    static boolean isOperatingClient() {
        ensureLookup();
        if (operatingClientField == null) {
            return false;
        }
        try {
            return operatingClientField.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static Slot getOriginSlot(Object operator) {
        if (operator == null) {
            return null;
        }
        ensureLookup();
        if (originSlotField == null) {
            return null;
        }
        try {
            Object value = originSlotField.get(operator);
            return value instanceof Slot slot ? slot : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void ensureLookup() {
        if (lookupAttempted) {
            return;
        }
        lookupAttempted = true;
        try {
            Class<?> clientSortClass = Class.forName("dev.terminalmc.clientsort.client.ClientSort");
            Field opField = clientSortClass.getField("operatingClient");
            opField.setAccessible(true);
            operatingClientField = opField;
        } catch (Throwable ignored) {
            operatingClientField = null;
        }
        try {
            Class<?> operatorClass =
                    Class.forName("dev.terminalmc.clientsort.client.inventory.operator.SingleUseOperator");
            Field slotField = operatorClass.getDeclaredField("originSlot");
            slotField.setAccessible(true);
            originSlotField = slotField;
        } catch (Throwable ignored) {
            originSlotField = null;
        }
    }
}
