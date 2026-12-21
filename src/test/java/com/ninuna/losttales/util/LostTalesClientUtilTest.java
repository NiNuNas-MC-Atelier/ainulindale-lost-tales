package com.ninuna.losttales.util;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertTrue;

public final class LostTalesClientUtilTest {

    @Test
    public void anItemWithoutLoreShowsNoLorePart() {
        List<String> tooltip = new ArrayList<String>();

        LostTalesClientUtil.addItemLore(tooltip, new String[0]);

        assertTrue(tooltip.isEmpty());
    }
}
