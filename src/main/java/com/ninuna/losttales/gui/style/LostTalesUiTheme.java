package com.ninuna.losttales.gui.style;

import com.ninuna.losttales.config.LostTalesConfig;

public final class LostTalesUiTheme {
    private static String primaryName;
    private static String secondaryName;
    private static String accentName;
    private static int primary;
    private static int secondary;
    private static int accent;
    private static int revision;

    private LostTalesUiTheme() {}

    public static int primaryRgb() {
        refresh();
        return primary;
    }

    public static int secondaryRgb() {
        refresh();
        return secondary;
    }

    public static int accentRgb() {
        refresh();
        return accent;
    }

    public static String accentName() {
        refresh();
        return accentName;
    }

    public static int revision() {
        refresh();
        return revision;
    }

    private static synchronized void refresh() {
        String primaryNow = LostTalesConfig.windowPrimaryColor;
        String secondaryNow = LostTalesConfig.windowSecondaryColor;
        String accentNow = LostTalesConfig.windowAccentColor;
        if (primaryNow == primaryName && secondaryNow == secondaryName
                && accentNow == accentName) {
            return;
        }
        primaryName = primaryNow;
        secondaryName = secondaryNow;
        accentName = accentNow;
        primary = LostTalesColors.rgb(LostTalesColors.paletteColor(primaryNow,
                LostTalesColors.PLUM_BLACK));
        secondary = LostTalesColors.rgb(LostTalesColors.paletteColor(
                secondaryNow, LostTalesColors.PLUM_GRAY));
        accent = LostTalesColors.rgb(LostTalesColors.paletteColor(accentNow,
                LostTalesColors.HONEY));
        revision++;
    }
}
