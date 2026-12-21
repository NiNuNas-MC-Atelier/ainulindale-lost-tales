package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesInputBinding;
import com.ninuna.losttales.client.keybinding.LostTalesKeyBindings;
import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiFramedButton;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

final class ViewsWindow extends SubWindowContent {
    static final SubWindowKind KIND = SubWindowKind.register("views",
            "gui.losttales.window.sub.views");
    static final LostTalesUiSheet ICON = LostTalesUiSheet.SPLIT;
    static final LostTalesUiSheet ICON_LIT = LostTalesUiSheet.SPLIT_LIT;
    static final int BUTTON = LostTalesUiInk.ICON_SIZE
            + 2 * LostTalesUiFramedButton.WIDE_INSET;
    private static final int GAP = WindowStyle.BUTTON_GAP;
    private static final int EDGE = WindowStyle.EDGE_GAP;
    private static final int DIVIDER = WindowStyle.DIVIDER_WIDTH;
    private static final int MAKE = -2;

    private final Map<String, LostTalesUiButtonMotion> motions =
            new HashMap<String, LostTalesUiButtonMotion>();
    private LostTalesUiHitBox drawnBox;
    private int pointed = -1;

    @Override
    public LostTalesUiSheet stripIcon() {
        return ICON;
    }

    @Override
    public int naturalWidth() {
        int own = Views.all().size() - Views.custom().size();
        int custom = Views.custom().size();
        return EDGE + own * BUTTON + (own - 1) * GAP + EDGE + DIVIDER + EDGE
                + custom * BUTTON + custom * GAP + BUTTON + EDGE;
    }

    @Override
    public int naturalHeight(int width) {
        return EDGE + BUTTON + EDGE;
    }

    @Override
    public int minWidth() {
        return naturalWidth();
    }

    @Override
    public int minHeight() {
        return naturalHeight(naturalWidth());
    }

    private static int dividerX(double left) {
        int own = Views.all().size() - Views.custom().size();
        return (int)left + EDGE + own * BUTTON + (own - 1) * GAP + EDGE;
    }

    private static LostTalesUiHitBox buttonBox(double left, double top,
                                               int index, List<View> views) {
        int own = views.size() - Views.custom().size();
        int at = index == MAKE ? views.size() : index;
        double x = left + EDGE + at * (BUTTON + GAP);
        if (at >= own) {
            x += EDGE + DIVIDER + EDGE - GAP;
        }
        return new LostTalesUiHitBox(x, top + EDGE, BUTTON, BUTTON);
    }

    private int buttonAt(double x, double y, List<View> views) {
        if (this.drawnBox == null) {
            return -1;
        }
        for (int index = 0; index < views.size(); index++) {
            if (buttonBox(this.drawnBox.left, this.drawnBox.top, index, views)
                    .contains(x, y)) {
                return index;
            }
        }
        return buttonBox(this.drawnBox.left, this.drawnBox.top, MAKE, views)
                .contains(x, y) ? MAKE : -1;
    }

    private LostTalesUiButtonMotion motion(String key) {
        LostTalesUiButtonMotion motion = this.motions.get(key);
        if (motion == null) {
            motion = new LostTalesUiButtonMotion(
                    LostTalesUiButtonMotion.Character.LIFT);
            this.motions.put(key, motion);
        }
        return motion;
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     int alpha, int surfaceAlpha) {
        List<View> views = Views.all();
        this.drawnBox = box;
        this.pointed = buttonAt(pointerX, pointerY, views);
        long now = System.nanoTime();
        boolean pressed = Mouse.isButtonDown(0);
        for (int index = 0; index < views.size(); index++) {
            View view = views.get(index);
            boolean under = index == this.pointed;
            LostTalesUiHitBox at = buttonBox(box.left, box.top, index, views);
            boolean open = Views.closedWhy(view).length() == 0;
            boolean lifts = under && open;
            LostTalesUiButtonMotion motion = motion(view.id());
            motion.advance(now, WindowView.isOn(view) || lifts, lifts,
                    lifts && pressed);
            drawSurface(at, motion.lit(), surfaceAlpha);
            WindowPage icon = iconOf(view);
            if (icon != null) {
                float iconX = (float)at.left + LostTalesUiFramedButton.WIDE_INSET;
                float iconY = (float)at.top + LostTalesUiFramedButton.WIDE_INSET;
                int ink = open ? alpha
                        : Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY);
                LostTalesUiButton.beginPose(motion, iconX, iconY,
                        LostTalesUiInk.ICON_SIZE, LostTalesUiInk.ICON_SIZE);
                try {
                    LostTalesUiInk.beginContent();
                    icon.drawIcon(minecraft, iconX, iconY, ink, TabMark.NONE);
                } finally {
                    LostTalesUiButton.endPose();
                }
            }
            LostTalesUiFramedButton.drawInk((float)at.left, (float)at.top,
                    (int)at.width, (int)at.height, motion.lit(), alpha);
        }
        drawMakeButton(box, views, now, pressed, alpha, surfaceAlpha);
        int divider = Math.round(WindowStyle.DIVIDER_ALPHA * alpha / 255.0F);
        WindowStyle.drawDivider(dividerX(box.left), (int)box.top + EDGE,
                BUTTON, divider);
    }

    private static void drawSurface(LostTalesUiHitBox at, float lit,
                                    int surfaceAlpha) {
        LostTalesUiFramedButton.drawSurface((float)at.left, (float)at.top,
                (float)at.width, (float)at.height, lit, surfaceAlpha);
    }

    private void drawMakeButton(LostTalesUiHitBox box, List<View> views,
                                long now, boolean pressed, int alpha,
                                int surfaceAlpha) {
        LostTalesUiHitBox at = buttonBox(box.left, box.top, MAKE, views);
        boolean can = Views.canMake();
        boolean under = can && this.pointed == MAKE;
        LostTalesUiButtonMotion motion = motion("+");
        motion.advance(now, under, under, under && pressed);
        drawSurface(at, motion.lit(), surfaceAlpha);
        int glyph = LostTalesUiSheet.PLUS.getWidth();
        float x = (float)at.left + LostTalesUiInk.centredStart((int)at.width,
                glyph);
        float y = (float)at.top + LostTalesUiInk.centredStart((int)at.height,
                LostTalesUiSheet.PLUS.getHeight());
        int ink = can ? alpha
                : Math.round(alpha * WindowStyle.UNAVAILABLE_OPACITY);
        LostTalesUiButton.beginPose(motion, x, y, glyph,
                LostTalesUiSheet.PLUS.getHeight());
        try {
            LostTalesUiInk.beginContent();
            LostTalesUiSheet.drawPairWithShadow(LostTalesUiSheet.PLUS,
                    LostTalesUiSheet.PLUS_LIT, can ? motion.lit() : 0.0F, x, y,
                    ink);
        } finally {
            LostTalesUiButton.endPose();
        }
        LostTalesUiFramedButton.drawInk((float)at.left, (float)at.top,
                (int)at.width, (int)at.height, motion.lit(), alpha);
    }

    private static WindowPage iconOf(View view) {
        if (view.isCustom()) {
            WindowPage front = null;
            List<Window> stacked = WindowLayout.stacked();
            for (int index = stacked.size() - 1; index >= 0 && front == null;
                    index--) {
                if (WindowLayout.viewOf(stacked.get(index)) == view) {
                    front = stacked.get(index).getActiveTab();
                }
            }
            return front != null ? front : WindowPages.tab(NewPage.PAGE_ID);
        }
        for (MenuWindow.Entry entry : TabMenus.everyPage(
                WindowScreen.current(), "")) {
            if (entry.icon != null
                    && Views.of(entry.icon.category()) == view) {
                return entry.icon;
            }
        }
        for (WindowPages.Page page : WindowPages.all()) {
            if (!page.opensByGame() && Views.of(page.category()) == view) {
                return page.tab();
            }
        }
        return null;
    }

    @Override
    public boolean pressed(WindowHover hover, double x, double y, int button) {
        List<View> views = Views.all();
        int index = buttonAt(x, y, views);
        WindowScreen screen = WindowScreen.current();
        if (index == -1 || screen == null) {
            return false;
        }
        LostTalesUiHitBox at = buttonBox(this.drawnBox.left, this.drawnBox.top,
                index, views);
        if (index == MAKE) {
            if (button == 0) {
                screen.makeView();
            }
            return true;
        }
        View view = views.get(index);
        if (button == 0) {
            String closed = Views.closedWhy(view);
            if (closed.length() > 0) {
                screen.sayWhyGreyedHere(closed);
            } else {
                screen.swapTo(view);
            }
        } else if (button == 1) {
            screen.showViewMenu(view, new SubWindowAnchor(
                    (int)Math.floor(at.left), (int)Math.floor(at.top),
                    (int)Math.ceil(at.right()), (int)Math.ceil(at.bottom()),
                    false, false, null));
        }
        return true;
    }

    @Override
    public PointerTip tip(FontRenderer font) {
        List<View> views = Views.all();
        boolean closed = this.pointed >= 0 && this.pointed < views.size()
                && Views.closedWhy(views.get(this.pointed)).length() > 0;
        return this.pointed == -1 || closed ? null
                : PointerTip.of(font, tipWords());
    }

    private String tipWords() {
        if (this.pointed == MAKE) {
            return Views.canMake() ? StatCollector.translateToLocal(
                    "gui.losttales.window.views.new") : "";
        }
        List<View> views = Views.all();
        if (this.pointed < 0 || this.pointed >= views.size()) {
            return "";
        }
        View view = views.get(this.pointed);
        if (view.category() == PageCategory.SETTINGS) {
            int key = LostTalesKeyBindings.getSettingsKeyBinding()
                    .getKeyCode();
            return key == Keyboard.KEY_NONE ? view.title()
                    : StatCollector.translateToLocalFormatted(
                            "gui.losttales.window.views.settings_key",
                            view.title(), WindowKeys.commandName(),
                            LostTalesInputBinding.getFallbackLabel(
                                    LostTalesInputBinding.Type.KEYBOARD, key));
        }
        return view.key() <= 0 ? view.title()
                : WindowBar.withKey(view.title(), view.key());
    }

    LostTalesUiHitBox firstContentBox(SubWindowAnchor anchor,
                                      LostTalesUiHitBox room) {
        int width = naturalWidth();
        return anchor.contentBoxFor(width, naturalHeight(width), room);
    }
}
