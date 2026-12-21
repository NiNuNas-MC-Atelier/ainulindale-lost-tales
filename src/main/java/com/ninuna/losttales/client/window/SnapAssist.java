package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

public final class SnapAssist {
    static final int CARD_GAP = 3;
    static final int ICON_GAP = 2;
    static final int PANE_PADDING = 8;

    private final MotionTransition shown =
            new MotionTransition(MotionIds.WINDOW_SNAP_ASSIST);
    private boolean open;
    private String snappedId;
    private Window.ScreenFill[] layout;
    private final List<Window.ScreenFill> zones =
            new ArrayList<Window.ScreenFill>();
    private List<Pane> panes = Collections.emptyList();
    private final Map<String, Float> lit = new HashMap<String, Float>();
    private long litNanos;

    public static final class Card {
        final String windowId;
        final Window.ScreenFill zone;
        final LostTalesUiHitBox box;

        Card(String windowId, Window.ScreenFill zone,
             LostTalesUiHitBox box) {
            this.windowId = windowId;
            this.zone = zone;
            this.box = box;
        }
    }

    static final class Pane {
        final SnapPreview.Pane glass;
        final List<Card> cards;

        Pane(SnapPreview.Pane glass, List<Card> cards) {
            this.glass = glass;
            this.cards = cards;
        }
    }

    public SnapAssist() {
        this.shown.settle(false);
    }

    public void offer(String windowId, Window.ScreenFill[] layout,
               Window.ScreenFill fill) {
        this.open = false;
        this.zones.clear();
        if (windowId == null || layout == null || fill == null) {
            return;
        }
        this.snappedId = windowId;
        this.layout = layout;
        for (Window.ScreenFill zone : layout) {
            if (zone != fill && !filledByAnother(zone)) {
                this.zones.add(zone);
            }
        }
        this.open = !this.zones.isEmpty() && !candidates().isEmpty();
    }

    public boolean isOpen() {
        return this.open;
    }

    public void close() {
        this.open = false;
    }

    private boolean filledByAnother(Window.ScreenFill zone) {
        for (Window window : WindowLayout.windows()) {
            if (!window.getId().equals(this.snappedId)
                    && window.getFill() == zone) {
                return true;
            }
        }
        return false;
    }

    private boolean inLayout(Window.ScreenFill fill) {
        if (this.layout == null) {
            return false;
        }
        for (Window.ScreenFill zone : this.layout) {
            if (zone == fill) {
                return true;
            }
        }
        return false;
    }

    List<Window> candidates() {
        List<Window> result = new ArrayList<Window>();
        for (Window window : otherWindows(this.snappedId)) {
            if (!inLayout(window.getFill())) {
                result.add(window);
            }
        }
        return result;
    }

    static List<Window> otherWindows(String windowId) {
        List<Window> result = new ArrayList<Window>();
        List<Window> windows = WindowLayout.windows();
        for (int index = windows.size() - 1; index >= 0; index--) {
            Window window = windows.get(index);
            if (window.getId().equals(windowId) || window.isLocked()
                    || WindowFrame.visibleTabs(window).isEmpty()) {
                continue;
            }
            result.add(window);
        }
        return result;
    }

    public void layOut(Minecraft minecraft, FontRenderer font, int screenWidth,
                int screenHeight) {
        float share = this.shown.advance(System.nanoTime(), this.open);
        if (!this.open && share <= 0.0F) {
            this.panes = Collections.emptyList();
            this.zones.clear();
            return;
        }
        if (!this.open) {
            return;
        }
        List<Window> windows = candidates();
        List<Pane> laid = new ArrayList<Pane>(this.zones.size());
        for (Window.ScreenFill zone : this.zones) {
            WindowPlacement.Box box = WindowPlacement.fillBounds(zone,
                    minecraft, screenWidth, screenHeight);
            SnapPreview.Pane glass = new SnapPreview.Pane(
                    Math.floor(box.x), Math.floor(box.y),
                    Math.floor(box.right()), Math.floor(box.bottom()));
            laid.add(new Pane(glass, cardsIn(glass, zone, windows, font)));
        }
        this.panes = laid;
    }

    private static List<Card> cardsIn(SnapPreview.Pane glass,
                                      Window.ScreenFill zone,
                                      List<Window> windows,
                                      FontRenderer font) {
        int room = (int)Math.floor(glass.right - glass.left) - 2 * PANE_PADDING;
        int height = LostTalesUiFramedButton.HEIGHT;
        int fits = Math.max(0, ((int)Math.floor(glass.bottom - glass.top)
                - 2 * PANE_PADDING + CARD_GAP) / (height + CARD_GAP));
        int count = Math.min(windows.size(), fits);
        if (room < LostTalesUiFramedButton.MIN_SIZE || count <= 0) {
            return Collections.emptyList();
        }
        int total = count * height + (count - 1) * CARD_GAP;
        int top = (int)Math.floor((glass.top + glass.bottom - total) / 2.0D);
        List<Card> cards = new ArrayList<Card>(count);
        for (int index = 0; index < count; index++) {
            Window window = windows.get(index);
            int width = Math.min(room, cardWidth(window, font));
            int left = (int)Math.floor((glass.left + glass.right - width)
                    / 2.0D);
            cards.add(new Card(window.getId(), zone, new LostTalesUiHitBox(
                    left, top + index * (height + CARD_GAP), width, height)));
        }
        return cards;
    }

    private static int cardWidth(Window window, FontRenderer font) {
        List<WindowPage> tabs = WindowFrame.visibleTabs(window);
        WindowPage front = WindowFrame.activeTab(window, tabs);
        int icons = tabs.size() * LostTalesUiInk.ICON_SIZE
                + Math.max(0, tabs.size() - 1) * ICON_GAP;
        int name = front == null || font == null ? 0
                : font.getStringWidth(front.title());
        return 2 * LostTalesUiFramedButton.INSET + icons
                + (name > 0 ? ICON_GAP + 1 + name : 0);
    }

    public Card cardAt(double x, double y) {
        if (!this.open) {
            return null;
        }
        for (Pane pane : this.panes) {
            for (Card card : pane.cards) {
                if (card.box.contains(x, y)) {
                    return card;
                }
            }
        }
        return null;
    }

    public void take(Card card) {
        Window window = card == null ? null
                : WindowLayout.window(card.windowId);
        if (window == null || window.isLocked()) {
            close();
            return;
        }
        WindowLayout.takeFill(window, card.zone);
        this.zones.remove(card.zone);
        if (this.zones.isEmpty() || candidates().isEmpty()) {
            close();
        }
    }

    public void draw(Minecraft minecraft, FontRenderer font,
              PointerRegions regions, Card hovered, float opacity) {
        float share = opacity * this.shown.clamped();
        if (this.panes.isEmpty() || share <= 0.0F) {
            return;
        }
        long now = System.nanoTime();
        double elapsed = this.litNanos == 0L ? 0.0D
                : (now - this.litNanos) / 1.0E9D;
        this.litNanos = now;
        int alpha = Math.round(255.0F * Math.min(1.0F, share));
        for (Pane pane : this.panes) {
            List<LostTalesUiHitBox> holes =
                    new ArrayList<LostTalesUiHitBox>(pane.cards.size());
            for (Card card : pane.cards) {
                holes.add(card.box);
            }
            SnapPreview.draw(minecraft, pane.glass, share, holes);
            for (Card card : pane.cards) {
                boolean pointed = hovered != null
                        && hovered.windowId.equals(card.windowId)
                        && hovered.zone == card.zone;
                float fade = WindowStyle.hoverFade(
                        litOf(card.windowId), pointed, elapsed);
                this.lit.put(card.windowId, Float.valueOf(fade));
                drawCard(minecraft, font, card, fade, pointed, share, alpha);
            }
            if (this.open && regions != null) {
                regions.addScreen((int)Math.floor(pane.glass.left),
                        (int)Math.floor(pane.glass.top),
                        (int)Math.ceil(pane.glass.right),
                        (int)Math.ceil(pane.glass.bottom));
            }
        }
    }

    private float litOf(String windowId) {
        Float fade = this.lit.get(windowId);
        return fade == null ? 0.0F : fade.floatValue();
    }

    private void drawCard(Minecraft minecraft, FontRenderer font, Card card,
                          float lit, boolean pointed, float share,
                          int alpha) {
        Window window = WindowLayout.window(card.windowId);
        if (window == null) {
            return;
        }
        float left = (float)card.box.left;
        float top = (float)card.box.top;
        int width = (int)card.box.width;
        int height = (int)card.box.height;
        LostTalesUiFramedButton.drawSurface(left, top, width, height, lit,
                Math.round(WindowStyle.INSET_ALPHA * share
                        * WindowStyle.opacity(minecraft)));
        List<WindowPage> tabs = WindowFrame.visibleTabs(window);
        WindowPage front = WindowFrame.activeTab(window, tabs);
        float right = left + width - LostTalesUiFramedButton.INSET;
        float x = left + LostTalesUiFramedButton.INSET;
        float iconTop = top + LostTalesUiFramedButton.INSET;
        LostTalesUiInk.beginContent();
        for (WindowPage tab : tabs) {
            if (x + LostTalesUiInk.ICON_SIZE > right) {
                break;
            }
            tab.drawIcon(minecraft, x, iconTop, alpha, TabMark.NONE);
            x += LostTalesUiInk.ICON_SIZE + ICON_GAP;
        }
        if (front != null && font != null && x < right) {
            int rgb = LostTalesUiInk.blend(
                    front.tone(),
                    LostTalesUiInk.IVORY, lit);
            LostTalesUiCutName.drawText(font, front.title(), (int)x + 1,
                    (int)top + LostTalesUiFramedButton.INSET
                            + LostTalesUiInk.centredStart(
                                    LostTalesUiInk.ICON_SIZE,
                                    LostTalesUiInk.CAP_HEIGHT),
                    (int)Math.floor(right - x - 1), rgb, alpha, this, card,
                    pointed);
        }
        LostTalesUiFramedButton.drawInk(left, top, width, height, lit, alpha);
    }
}
