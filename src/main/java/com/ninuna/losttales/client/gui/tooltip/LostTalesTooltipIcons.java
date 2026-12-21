package com.ninuna.losttales.client.gui.tooltip;

import com.ninuna.losttales.client.input.LostTalesInputBinding;
import com.ninuna.losttales.client.input.LostTalesInputIconRenderer;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.settings.KeyBinding;

// A tooltip is just strings, so an icon travels as a marked span with its plain label. Without the
// coremod nothing strips the marks, so #key hands back the plain label.
@SideOnly(Side.CLIENT)
public final class LostTalesTooltipIcons {
    // Set by the coremod once the tooltip renderer is patched. Nothing writes a marker before that.
    public static final String ACTIVE_PROPERTY =
            "losttales.tooltipIconTransformer.active";
    static final char SPAN_START = '\uE000';
    static final char SPAN_END = '\uE001';
    private static final int CODE_BASE = 0xE100;
    private static final int CODE_BIAS = 256;
    private static final int MIN_CODE = -CODE_BIAS;
    private static final int MAX_CODE = 255;

    private LostTalesTooltipIcons() {}

    public static String key(int keyCode, String fallbackLabel) {
        String label = fallbackLabel == null ? "" : fallbackLabel;
        if (!isAvailable() || keyCode < MIN_CODE || keyCode > MAX_CODE) {
            return label;
        }
        return SPAN_START
                + String.valueOf((char)(CODE_BASE + CODE_BIAS + keyCode))
                + label + SPAN_END;
    }

    public static String key(KeyBinding keyBinding, String fallbackLabel) {
        if (keyBinding == null) {
            return fallbackLabel == null ? "" : fallbackLabel;
        }
        return key(keyBinding.getKeyCode(), fallbackLabel);
    }

    public static boolean isAvailable() {
        return Boolean.getBoolean(ACTIVE_PROPERTY);
    }

    static boolean hasIcon(String line) {
        return line != null && line.indexOf(SPAN_START) >= 0;
    }

    static int decodeKeyCode(char marker) {
        return marker - CODE_BASE - CODE_BIAS;
    }

    static int measureIcon(Minecraft minecraft, int keyCode) {
        return (int)Math.ceil(LostTalesInputIconRenderer.windowWidth(
                minecraft, LostTalesInputBinding.getType(keyCode), keyCode));
    }

    static int drawIcon(
            Minecraft minecraft, int keyCode, float x, int textY) {
        LostTalesInputIconRenderer.drawInput(minecraft,
                LostTalesInputBinding.getType(keyCode), keyCode, x,
                LostTalesInputIconRenderer.windowTop(textY,
                        LostTalesUiInk.CAP_HEIGHT + LostTalesUiInk.SHADOW_OFFSET),
                LostTalesInputIconRenderer.windowScale());
        return measureIcon(minecraft, keyCode);
    }

    static int measureLine(
            Minecraft minecraft, FontRenderer font, String line) {
        if (line == null) {
            return 0;
        }
        if (!hasIcon(line)) {
            return font.getStringWidth(line);
        }
        int width = 0;
        int index = 0;
        String format = "";
        while (index < line.length()) {
            int start = line.indexOf(SPAN_START, index);
            if (start < 0) {
                width += font.getStringWidth(
                        format + line.substring(index));
                break;
            }
            String before = line.substring(index, start);
            width += font.getStringWidth(format + before);
            format = carryFormat(format, before);
            int end = line.indexOf(SPAN_END, start);
            if (end < 0 || start + 1 >= line.length()) {
                width += font.getStringWidth(
                        format + line.substring(start));
                break;
            }
            width += measureIcon(minecraft,
                    decodeKeyCode(line.charAt(start + 1)));
            index = end + 1;
        }
        return width;
    }

    // Each drawn segment starts a fresh string, so the codes so far are applied again after the
    // icon.
    static String carryFormat(String active, String segment) {
        String carried = active == null ? "" : active;
        for (int index = 0; index + 1 < segment.length(); index++) {
            if (segment.charAt(index) != '§') {
                continue;
            }
            char code = Character.toLowerCase(segment.charAt(index + 1));
            if (code == 'r') {
                carried = "";
            } else if (isColorCode(code)) {
                carried = "§" + code;
            } else if (isStyleCode(code)) {
                carried = carried + "§" + code;
            }
        }
        return carried;
    }

    private static boolean isColorCode(char code) {
        return (code >= '0' && code <= '9')
                || (code >= 'a' && code <= 'f');
    }

    private static boolean isStyleCode(char code) {
        return code >= 'k' && code <= 'o';
    }
}
