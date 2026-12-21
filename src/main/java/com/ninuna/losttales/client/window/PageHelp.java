package com.ninuna.losttales.client.window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.StatCollector;

public final class PageHelp {
    public final List<String> guide;
    public final List<PageKeys.Area> areas;

    public PageHelp(List<String> guide, List<PageKeys.Area> areas) {
        this.guide = guide == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(guide));
        this.areas = areas == null ? Collections.<PageKeys.Area>emptyList()
                : Collections.unmodifiableList(
                        new ArrayList<PageKeys.Area>(areas));
    }

    public static List<String> paragraphs(String prefix) {
        List<String> read = new ArrayList<String>();
        for (int index = 1; index <= 12; index++) {
            String key = prefix + "." + index;
            if (!StatCollector.canTranslate(key)) {
                break;
            }
            read.add(StatCollector.translateToLocal(key));
        }
        return read;
    }
}
