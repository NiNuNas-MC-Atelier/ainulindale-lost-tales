package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesUiCornerCut;

final class CornerCuts {
    private CornerCuts() {}

    static float cutFrom(LostTalesUiCornerCut cut, float y) {
        float column = Float.POSITIVE_INFINITY;
        for (int band = 0; band < cut.bands(); band++) {
            if (y >= cut.bandTop(band)) {
                column = cut.bandColumn(band);
            }
        }
        return column;
    }

    static boolean cuts(LostTalesUiCornerCut cut, float x, float y) {
        return x >= cutFrom(cut, y);
    }
}
