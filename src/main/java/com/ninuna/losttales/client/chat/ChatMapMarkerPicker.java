package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerUsageStore;
import com.ninuna.losttales.client.mapmarker.LostTalesMapMarkerData;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.TabIcons;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarkerIcon;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

// The server checks the marker again on send.
final class ChatMapMarkerPicker extends ChatPickerPanel {
    private static final int ROW_WIDTH = 116;
    private static final long REFRESH_INTERVAL_NANOS = 500L * 1000000L;
    private static final String TYPE_KEY_PREFIX =
            "gui.losttales.chat.marker.type.";

    private List<ChatShareCandidates.MarkerEntry> markers =
            new ArrayList<ChatShareCandidates.MarkerEntry>();
    private long markersBuiltNanos;

    void refresh() {
        if (!isOpen()) {
            return;
        }
        long now = System.nanoTime();
        if (this.markersBuiltNanos != 0L
                && now - this.markersBuiltNanos < REFRESH_INTERVAL_NANOS) {
            return;
        }
        this.markersBuiltNanos = now;
        this.markers = ChatShareCandidates.markers();
    }

    @Override
    int naturalColumns() {
        return 1;
    }

    @Override
    boolean stretchesCells() {
        return true;
    }

    @Override
    int cellWidth() {
        return ROW_WIDTH;
    }

    @Override
    int cellHeight() {
        return MenuWindow.rowHeight();
    }

    @Override
    List<Section> buildSections(String query) {
        String lowered = query.toLowerCase(Locale.ROOT);
        if (lowered.length() > 0) {
            List<Entry> filtered = new ArrayList<Entry>();
            for (ChatShareCandidates.MarkerEntry marker : this.markers) {
                if (marker.answers(lowered)) {
                    filtered.add(new Entry(marker));
                }
            }
            List<Section> results = new ArrayList<Section>(1);
            results.add(new Section(null, false, filtered));
            return results;
        }
        Map<String, ChatShareCandidates.MarkerEntry> byId =
                new HashMap<String, ChatShareCandidates.MarkerEntry>();
        TreeMap<Integer, List<Entry>> byType =
                new TreeMap<Integer, List<Entry>>();
        for (ChatShareCandidates.MarkerEntry marker : this.markers) {
            byId.put(marker.marker.getId(), marker);
            LostTalesCompassMarkerIcon type = typeOf(marker.marker);
            List<Entry> entries = byType.get(Integer.valueOf(type.ordinal()));
            if (entries == null) {
                entries = new ArrayList<Entry>();
                byType.put(Integer.valueOf(type.ordinal()), entries);
            }
            entries.add(new Entry(marker));
        }
        List<Section> sections = new ArrayList<Section>(byType.size() + 2);
        addIdSection(sections, "gui.losttales.chat.marker.favorites",
                LostTalesClientMapMarkerUsageStore.getFavorites(), byId);
        addIdSection(sections, "gui.losttales.chat.marker.recent",
                LostTalesClientMapMarkerUsageStore.getRecentlyTravelled(),
                byId);
        for (Map.Entry<Integer, List<Entry>> type : byType.entrySet()) {
            sections.add(new Section(typeLabel(
                    LostTalesCompassMarkerIcon.values()[type.getKey()
                            .intValue()]), true, type.getValue()));
        }
        if (sections.isEmpty()) {
            sections.add(new Section(null, false, null));
        }
        return sections;
    }

    private static void addIdSection(
            List<Section> sections, String labelKey, List<String> ids,
            Map<String, ChatShareCandidates.MarkerEntry> byId) {
        List<Entry> entries = new ArrayList<Entry>(ids.size());
        for (int index = 0; index < ids.size(); index++) {
            ChatShareCandidates.MarkerEntry marker = byId.get(ids.get(index));
            if (marker != null) {
                entries.add(new Entry(marker));
            }
        }
        if (!entries.isEmpty()) {
            sections.add(new Section(
                    StatCollector.translateToLocal(labelKey), true, entries));
        }
    }

    static LostTalesCompassMarkerIcon typeOf(LostTalesMapMarkerData marker) {
        LostTalesCompassMarkerIcon icon =
                LostTalesCompassMarkerIcon.fromName(marker.getIconName());
        if (isDirection(icon)) {
            return LostTalesCompassMarkerIcon.N;
        }
        for (LostTalesCompassMarkerIcon candidate
                : LostTalesCompassMarkerIcon.values()) {
            if (candidate.getU() == icon.getU()
                    && candidate.getV() == icon.getV()) {
                return candidate;
            }
        }
        return icon;
    }

    private static boolean isDirection(LostTalesCompassMarkerIcon icon) {
        return icon.ordinal() >= LostTalesCompassMarkerIcon.N.ordinal()
                && icon.ordinal() <= LostTalesCompassMarkerIcon.NW.ordinal();
    }

    private static String typeLabel(LostTalesCompassMarkerIcon type) {
        String name = isDirection(type) ? "direction"
                : type.name().toLowerCase(Locale.ROOT);
        String key = TYPE_KEY_PREFIX + name;
        String translated = StatCollector.translateToLocal(key);
        if (!key.equals(translated)) {
            return translated;
        }
        String plain = name.replace('_', ' ');
        return Character.toUpperCase(plain.charAt(0)) + plain.substring(1);
    }

    @Override
    void drawEntry(Minecraft minecraft, Entry entry, int x, int y,
                   int width, int alpha, boolean hovered) {
        ChatShareCandidates.MarkerEntry marker =
                (ChatShareCandidates.MarkerEntry)entry.value;
        LostTalesMapMarkerData data = marker.marker;
        int labelTop = y + LostTalesUiInk.centredStart(cellHeight(),
                LostTalesUiInk.CAP_HEIGHT);
        ChatInlineIcons.drawMarker(minecraft, data.getIconName(),
                ChatInlineIcons.markerRgb(data.getColorName()),
                x + ICON_LEFT, labelTop + ChatInlineIcons.CONTENT_TOP_OFFSET,
                ChatInlineIcons.CONTENT_SIZE, alpha);
        LostTalesUiSheet heart = LostTalesClientMapMarkerUsageStore
                .isFavorite(data.getId()) ? LostTalesUiSheet.HEART_FAVORITE
                : hovered ? LostTalesUiSheet.HEART : null;
        int heartX = x + width - MenuWindow.PADDING_X
                - LostTalesUiSheet.HEART.getWidth();
        if (heart != null) {
            heart.drawWithShadow(heartX, labelTop + Math.floorDiv(
                    LostTalesUiInk.CAP_HEIGHT - heart.getHeight(), 2), alpha);
        }
        drawName(minecraft.fontRenderer, marker.label(), x + LABEL_LEFT,
                labelTop, heartX - TabIcons.GAP - (x + LABEL_LEFT), alpha,
                hovered);
    }

    @Override
    String tooltip(Entry entry) {
        ChatShareCandidates.MarkerEntry marker =
                (ChatShareCandidates.MarkerEntry)entry.value;
        return marker.label() + "  X " + Math.round(marker.marker.getX())
                + "  Z " + Math.round(marker.marker.getZ());
    }

    @Override
    String insertionText(Entry entry) {
        return ((ChatShareCandidates.MarkerEntry)entry.value).token() + " ";
    }

    boolean toggleFavoriteAt(LostTalesUiHitBox box, double x, double y) {
        Entry entry = entryAt(box, x, y);
        if (entry == null) {
            return false;
        }
        LostTalesClientMapMarkerUsageStore.toggleFavorite(
                ((ChatShareCandidates.MarkerEntry)entry.value).marker.getId());
        return true;
    }

    @Override
    LostTalesUiSheet buttonGlyph() {
        return LostTalesUiSheet.MAP_MARKER;
    }

    @Override
    LostTalesUiSheet buttonGlyphLit() {
        return LostTalesUiSheet.MAP_MARKER_HOVER;
    }
}
