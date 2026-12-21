package com.ninuna.losttales.client.gui;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;

// Only the pointer's artwork uses this, so a wrong answer just shows the wrong cursor. Everything
// fails closed.
@SideOnly(Side.CLIENT)
public final class LostTalesGuiPointerTargets {
    private static Field buttonListField;
    private static Field hoveredSlotField;
    private static boolean reflectionReady;
    private static boolean reflectionFailed;

    private LostTalesGuiPointerTargets() {}

    public static LostTalesPointer.Pose poseFor(GuiScreen gui, int mouseX,
                                                  int mouseY) {
        if (gui instanceof LostTalesPointerOwner) {
            try {
                LostTalesPointer.Pose pose = ((LostTalesPointerOwner)gui)
                        .pointerPose(mouseX, mouseY);
                return pose == null ? LostTalesPointer.Pose.ARROW : pose;
            } catch (Throwable ignored) {
                return LostTalesPointer.Pose.ARROW;
            }
        }
        return isOverInteractable(gui, mouseX, mouseY)
                ? LostTalesPointer.Pose.HAND : LostTalesPointer.Pose.ARROW;
    }

    public static boolean isOverInteractable(
            GuiScreen gui, int mouseX, int mouseY) {
        if (gui == null) {
            return false;
        }
        try {
            if (gui instanceof LostTalesPointerInteractable) {
                return ((LostTalesPointerInteractable)gui)
                        .isPointerOverInteractable(mouseX, mouseY);
            }
            return isOverEnabledButton(gui, mouseX, mouseY)
                    || isOverContainerSlot(gui);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isOverEnabledButton(
            GuiScreen gui, int mouseX, int mouseY) {
        if (!ensureReflection()) {
            return false;
        }
        List<?> buttons;
        try {
            buttons = (List<?>)buttonListField.get(gui);
        } catch (Throwable throwable) {
            markReflectionFailed(throwable);
            return false;
        }
        if (buttons == null) {
            return false;
        }
        for (int index = 0; index < buttons.size(); index++) {
            Object value = buttons.get(index);
            if (!(value instanceof GuiButton)) {
                continue;
            }
            GuiButton button = (GuiButton)value;
            if (button.visible && button.enabled
                    && mouseX >= button.xPosition
                    && mouseX < button.xPosition + button.width
                    && mouseY >= button.yPosition
                    && mouseY < button.yPosition + button.height) {
                return true;
            }
        }
        return false;
    }

    public static boolean isOverContainerSlot(GuiScreen gui) {
        if (!(gui instanceof GuiContainer) || !ensureReflection()) {
            return false;
        }
        try {
            return hoveredSlotField.get(gui) != null;
        } catch (Throwable throwable) {
            markReflectionFailed(throwable);
            return false;
        }
    }

    private static synchronized boolean ensureReflection() {
        if (reflectionReady) {
            return true;
        }
        if (reflectionFailed) {
            return false;
        }
        try {
            // Both names, and the type is checked, since GuiScreen keeps two lists side by side.
            buttonListField = field(GuiScreen.class, List.class,
                    "buttonList", "field_146292_n");
            hoveredSlotField = field(GuiContainer.class, Slot.class,
                    "theSlot", "field_147006_u");
            reflectionReady = true;
            return true;
        } catch (Throwable throwable) {
            markReflectionFailed(throwable);
            return false;
        }
    }

    private static Field field(
            Class<?> owner, Class<?> type, String... names)
            throws NoSuchFieldException {
        for (int index = 0; index < names.length; index++) {
            try {
                Field candidate = owner.getDeclaredField(names[index]);
                if (type.isAssignableFrom(candidate.getType())) {
                    candidate.setAccessible(true);
                    return candidate;
                }
            } catch (NoSuchFieldException ignored) {
                // Try the other naming convention.
            }
        }
        throw new NoSuchFieldException(
                owner.getName() + "." + names[0]);
    }

    private static synchronized void markReflectionFailed(Throwable cause) {
        if (reflectionFailed) {
            return;
        }
        reflectionReady = false;
        reflectionFailed = true;
        buttonListField = null;
        hoveredSlotField = null;
        FMLLog.warning(
                "[%s] Pointer artwork is off, so the plain pointer is drawn everywhere (%s)",
                LostTalesMetaData.MOD_ID,
                cause == null ? "unknown error" : cause.toString());
    }
}
