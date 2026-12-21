package com.ninuna.losttales.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.item.Item;

// id, id@meta, id*count or id@meta*count, like minecraft:wool@14*2. The one parser for it, so
// rewards and their text always match.
public final class LostTalesQuestItemSpec {
    public static final int MAX_REWARD_COUNT = 36 * 64;

    private final String itemId;
    private final int count;
    private final int meta;

    private LostTalesQuestItemSpec(String itemId, int count, int meta) {
        this.itemId = itemId;
        this.count = count;
        this.meta = meta;
    }

    public static LostTalesQuestItemSpec parse(String written,
            int defaultCount, int defaultMeta) {
        String spec = written == null ? "" : written.trim();
        int count = Math.max(1, defaultCount);
        int meta = Math.max(0, defaultMeta);
        int star = spec.lastIndexOf('*');
        if (star >= 0 && star + 1 < spec.length()) {
            count = Math.max(1, LostTalesQuestParams.parseInt(spec.substring(star + 1), count));
            spec = spec.substring(0, star);
        }
        int at = spec.lastIndexOf('@');
        if (at >= 0 && at + 1 < spec.length()) {
            meta = Math.max(0, LostTalesQuestParams.parseInt(spec.substring(at + 1), meta));
            spec = spec.substring(0, at);
        }
        String id = spec.trim();
        if (id.length() > 0 && id.indexOf(':') < 0) {
            id = "minecraft:" + id;
        }
        return new LostTalesQuestItemSpec(id, count, meta);
    }

    public static LostTalesQuestItemSpec rewardItem(Map<String, String> rewards) {
        String written = LostTalesQuestParams.value(rewards, "item");
        if (written.length() == 0) {
            return null;
        }
        LostTalesQuestItemSpec item = parse(written,
                LostTalesQuestParams.parseInt(rewards.get("count"), 1),
                LostTalesQuestParams.parseInt(rewards.get("meta"), 0));
        return item.isEmpty() ? null : item.rewarded();
    }

    public static List<LostTalesQuestItemSpec> rewardItems(Map<String, String> rewards) {
        List<LostTalesQuestItemSpec> items = new ArrayList<LostTalesQuestItemSpec>();
        String written = LostTalesQuestParams.value(rewards, "items");
        if (written.length() == 0) {
            return items;
        }
        for (String part : written.split(",")) {
            LostTalesQuestItemSpec item = parse(part, 1, 0);
            if (!item.isEmpty()) {
                items.add(item.rewarded());
            }
        }
        return items;
    }

    LostTalesQuestItemSpec rewarded() {
        return this.count <= MAX_REWARD_COUNT ? this
                : new LostTalesQuestItemSpec(this.itemId, MAX_REWARD_COUNT, this.meta);
    }

    public String getItemId() {
        return this.itemId;
    }

    public int getCount() {
        return this.count;
    }

    public int getMeta() {
        return this.meta;
    }

    public boolean isEmpty() {
        return this.itemId.length() == 0;
    }

    public Item item() {
        if (isEmpty()) {
            return null;
        }
        Object found = Item.itemRegistry.getObject(this.itemId);
        if (!(found instanceof Item)) {
            found = Item.itemRegistry.getObject(
                    this.itemId.toLowerCase(Locale.ROOT));
        }
        return found instanceof Item ? (Item) found : null;
    }
}
