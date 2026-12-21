package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

final class ChatItemPicker extends ChatPickerPanel {
    private static final int CELL_SIZE = 14;
    private static final int COLUMNS = 6;
    private static final long REFRESH_INTERVAL_NANOS = 250L * 1000000L;

    private List<ChatShareCandidates.ItemEntry> items =
            new ArrayList<ChatShareCandidates.ItemEntry>();
    private long itemsBuiltNanos;

    void refresh(net.minecraft.entity.player.EntityPlayer player) {
        if (!isOpen()) {
            return;
        }
        long now = System.nanoTime();
        if (this.itemsBuiltNanos != 0L
                && now - this.itemsBuiltNanos < REFRESH_INTERVAL_NANOS) {
            return;
        }
        this.itemsBuiltNanos = now;
        List<ChatShareCandidates.ItemEntry> built =
                ChatShareCandidates.items(player);
        if (!ChatShareCandidates.sameItems(built, this.items)) {
            this.items = built;
        }
    }

    @Override
    int naturalColumns() {
        return COLUMNS;
    }

    @Override
    int cellWidth() {
        return CELL_SIZE;
    }

    @Override
    int cellHeight() {
        return CELL_SIZE;
    }

    @Override
    List<Section> buildSections(String query) {
        List<Entry> hotbar = new ArrayList<Entry>();
        List<Entry> inventory = new ArrayList<Entry>();
        List<Entry> armor = new ArrayList<Entry>();
        for (ChatShareCandidates.ItemEntry item : this.items) {
            if (query.length() > 0 && !ChatShareTokenParser.normalizeName(
                    item.name).contains(query.toLowerCase(Locale.ROOT))) {
                continue;
            }
            Entry entry = new Entry(item);
            if (item.slot <= ChatShareCandidates.HOTBAR_END) {
                hotbar.add(entry);
            } else if (item.slot >= ChatShareCandidates.ARMOR_START) {
                armor.add(entry);
            } else {
                inventory.add(entry);
            }
        }
        List<Section> sections = new ArrayList<Section>(3);
        if (!hotbar.isEmpty()) {
            sections.add(new Section(StatCollector.translateToLocal(
                    "gui.losttales.chat.share.hotbar"), true, hotbar));
        }
        if (!inventory.isEmpty()) {
            sections.add(new Section(StatCollector.translateToLocal(
                    "gui.losttales.chat.share.inventory"), true, inventory));
        }
        if (!armor.isEmpty()) {
            sections.add(new Section(StatCollector.translateToLocal(
                    "gui.losttales.chat.share.armor"), true, armor));
        }
        if (sections.isEmpty()) {
            sections.add(new Section(null, false, null));
        }
        return sections;
    }

    @Override
    void drawEntry(Minecraft minecraft, Entry entry, int x, int y,
                   int width, int alpha, boolean hovered) {
        ChatShareCandidates.ItemEntry item =
                (ChatShareCandidates.ItemEntry)entry.value;
        LostTalesUiItemIcon.drawFitted(minecraft, item.stack,
                x + (CELL_SIZE - ChatInlineIcons.CONTENT_SIZE) / 2.0F,
                y + (CELL_SIZE - ChatInlineIcons.CONTENT_SIZE) / 2.0F,
                ChatInlineIcons.CONTENT_SIZE, alpha);
    }

    @Override
    String tooltip(Entry entry) {
        return ((ChatShareCandidates.ItemEntry)entry.value).label();
    }

    @Override
    String insertionText(Entry entry) {
        return ((ChatShareCandidates.ItemEntry)entry.value).token() + " ";
    }

    @Override
    LostTalesUiSheet buttonGlyph() {
        return LostTalesUiSheet.ITEM;
    }

    @Override
    LostTalesUiSheet buttonGlyphLit() {
        return LostTalesUiSheet.ITEM_HOVER;
    }
}
