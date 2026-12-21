package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareSuggester;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.player.EntityPlayer;

final class ChatShareSuggestionBox extends ChatSuggestionBox {
    private static final int ICON_GAP = 4;
    private static final long REFRESH_INTERVAL_NANOS = 250L * 1000000L;

    private List<ChatShareCandidates.ItemEntry> items =
            Collections.emptyList();
    private List<ChatShareCandidates.MarkerEntry> markers =
            Collections.emptyList();
    private List<ChatShareCandidates.QuestEntry> quests =
            Collections.emptyList();
    private List<ChatShareCandidates.Entry> matches = Collections.emptyList();
    private ChatShareSuggester.Query query;
    private int selectedIndex;
    private int dismissedOpenIndex = -1;
    private long candidatesBuiltNanos;
    private String lastPrefix;
    private ChatShareKind lastKind;

    void update(String text, int cursor, EntityPlayer player) {
        ChatShareSuggester.Query found =
                ChatShareSuggester.findQuery(text, cursor);
        if (found == null) {
            this.query = null;
            this.matches = Collections.emptyList();
            this.dismissedOpenIndex = -1;
            this.lastPrefix = null;
            this.lastKind = null;
            return;
        }
        if (found.openIndex != this.dismissedOpenIndex) {
            this.dismissedOpenIndex = -1;
        }
        boolean candidatesChanged = refreshCandidates(player);
        boolean changed = this.query == null
                || this.query.openIndex != found.openIndex
                || found.kind != this.lastKind
                || !found.prefix.equals(this.lastPrefix);
        this.query = found;
        if (changed || candidatesChanged) {
            this.lastPrefix = found.prefix;
            this.lastKind = found.kind;
            List<? extends ChatShareCandidates.Entry> pool =
                    found.kind == ChatShareKind.MARKER ? this.markers
                    : found.kind == ChatShareKind.QUEST ? this.quests
                    : this.items;
            List<String> labels = new ArrayList<String>(pool.size());
            for (int index = 0; index < pool.size(); index++) {
                labels.add(pool.get(index).name);
            }
            List<Integer> indices = ChatShareSuggester.matches(
                    found.prefix, labels, MAX_ROWS);
            List<ChatShareCandidates.Entry> result =
                    new ArrayList<ChatShareCandidates.Entry>(indices.size());
            for (int index = 0; index < indices.size(); index++) {
                result.add(pool.get(indices.get(index).intValue()));
            }
            this.matches = result;
            if (changed || this.selectedIndex >= this.matches.size()) {
                this.selectedIndex = 0;
            }
        }
    }

    private boolean refreshCandidates(EntityPlayer player) {
        long now = System.nanoTime();
        if (this.candidatesBuiltNanos != 0L
                && now - this.candidatesBuiltNanos < REFRESH_INTERVAL_NANOS) {
            return false;
        }
        this.candidatesBuiltNanos = now;
        List<ChatShareCandidates.ItemEntry> builtItems =
                ChatShareCandidates.items(player);
        List<ChatShareCandidates.MarkerEntry> builtMarkers =
                ChatShareCandidates.markers();
        List<ChatShareCandidates.QuestEntry> builtQuests =
                ChatShareCandidates.quests();
        boolean changed = !ChatShareCandidates.sameItems(
                builtItems, this.items)
                || builtMarkers.size() != this.markers.size()
                || builtQuests.size() != this.quests.size();
        this.items = builtItems;
        this.markers = builtMarkers;
        this.quests = builtQuests;
        return changed;
    }

    @Override
    boolean isActive() {
        return this.query != null && !this.matches.isEmpty()
                && this.query.openIndex != this.dismissedOpenIndex;
    }

    ChatShareCandidates.Entry getSelected() {
        return isActive() && this.selectedIndex < this.matches.size()
                ? this.matches.get(this.selectedIndex) : null;
    }

    ChatShareSuggester.Query getQuery() {
        return this.query;
    }

    void moveSelection(int delta) {
        if (!isActive()) {
            return;
        }
        int size = this.matches.size();
        this.selectedIndex =
                ((this.selectedIndex + delta) % size + size) % size;
    }

    void dismiss() {
        if (this.query != null) {
            this.dismissedOpenIndex = this.query.openIndex;
        }
    }

    @Override
    int shownRows() {
        return this.matches.size();
    }

    ChatShareCandidates.Entry at(int row) {
        return row >= 0 && row < this.matches.size()
                ? this.matches.get(row) : null;
    }

    void draw(Minecraft minecraft, FontRenderer font,
              PointerRegions regions, int screenHeight,
              int inputX, double mouseX, double mouseY) {
        if (!isActive()) {
            return;
        }
        int hoveredRow = rowAt(font, mouseX, mouseY, screenHeight, inputX);
        if (hoveredRow >= 0) {
            this.selectedIndex = hoveredRow;
        }
        int top = drawFrame(font, regions, screenHeight, inputX,
                this.selectedIndex < this.matches.size()
                        ? this.selectedIndex : -1);
        for (int row = 0; row < this.matches.size(); row++) {
            ChatShareCandidates.Entry entry = this.matches.get(row);
            int rowTop = top + PADDING + row * ROW_HEIGHT;
            drawIcon(minecraft, entry, inputX + PADDING, rowTop + 1);
            LostTalesChatVisualStyle.drawPlain(font, entry.label(),
                    inputX + PADDING + ICON_SLOT + ICON_GAP, rowTop + 2,
                    255);
        }
    }

    private static final int ICON_SLOT = ChatInlineIcons.SLOT_WIDTH;

    private static void drawIcon(Minecraft minecraft,
                                 ChatShareCandidates.Entry entry,
                                 int x, int y) {
        float boxX = ChatInlineIcons.boxLeft(x, ICON_SLOT);
        float boxY = ChatInlineIcons.boxTop(y + 1, ICON_SLOT);
        if (entry instanceof ChatShareCandidates.ItemEntry) {
            LostTalesUiItemIcon.drawFitted(minecraft,
                    ((ChatShareCandidates.ItemEntry)entry).stack,
                    boxX, boxY, ChatInlineIcons.CONTENT_SIZE, 255);
        } else if (entry instanceof ChatShareCandidates.MarkerEntry) {
            ChatShareCandidates.MarkerEntry marker =
                    (ChatShareCandidates.MarkerEntry)entry;
            ChatInlineIcons.drawMarker(minecraft, marker.marker.getIconName(),
                    ChatInlineIcons.markerRgb(marker.marker.getColorName()),
                    boxX, boxY, ChatInlineIcons.CONTENT_SIZE, 255);
        } else if (entry instanceof ChatShareCandidates.QuestEntry) {
            LostTalesUiSheet.QUEST.drawWithShadow(boxX, boxY, 255);
        }
    }

    @Override
    int boxWidth(FontRenderer font) {
        int width = 0;
        for (int index = 0; index < this.matches.size(); index++) {
            width = Math.max(width,
                    font.getStringWidth(this.matches.get(index).label()));
        }
        return PADDING + ICON_SLOT + ICON_GAP + width + PADDING;
    }
}
