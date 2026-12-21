package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiRegionBlur;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiLayerFade;
import com.ninuna.losttales.gui.style.LostTalesUiRules;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import com.ninuna.losttales.gui.style.LostTalesUiWindowFrame;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiNewChat;
import org.lwjgl.opengl.GL11;

public final class WindowDrawing {
    private WindowDrawing() {}

    public static void layOutPage(Minecraft minecraft, Window window,
                                  WindowFrame frame, OtherPage page,
                                  int screenWidth, int screenHeight,
                                  LostTalesGuiAnimationSample opening) {
        frame.showPage(page);
        frame.advanceFill(Borderless.fillOf(window));
        WindowPlacement.Box box = WindowPlacement.windowBounds(
                window, minecraft, screenWidth, screenHeight);
        GuiNewChat chat = WindowPlacement.chat(minecraft);
        frame.begin(box, chat == null ? 1.0F : chat.func_146244_h(),
                opening.getTranslationX(), opening.getTranslationY());
        frame.setStackTop(frame.boxTop + frame.motionY
                + TabRow.ROW_HEIGHT
                + WindowPlacement.TOOL_STRIP_HEIGHT
                + WindowPlacement.HISTORY_TOP_MARGIN);
        frame.drawn = true;
        WindowSplit split = window.shownSplit();
        if (shows(split, page)) {
            frame.showSplit(split, page, split.other(page));
        }
        LostTalesUiHitBox shown = frame.drawnBox();
        cutBehind(shown, opening.getOpacity());
        softenBehind(shown, opening.getOpacity());
        beginStackFade(minecraft, frame, shown);
    }

    private static final LostTalesUiLayerFade STACK_FADE = new LostTalesUiLayerFade();
    private static boolean stackFading;

    public static void beginStackFade(Minecraft minecraft, WindowFrame frame,
                                      LostTalesUiHitBox box) {
        if (stackFading || frame == null || box == null
                || frame.stackShare >= 1.0F) {
            return;
        }
        int ring = WindowPlacement.FRAME_WIDTH + LostTalesUiInk.SHADOW_OFFSET;
        stackFading = STACK_FADE.begin(minecraft, box.left - ring,
                box.top - ring, box.width + 2 * ring, box.height + 2 * ring);
    }

    static void endStackFade(Minecraft minecraft, WindowFrame frame) {
        if (stackFading) {
            stackFading = false;
            STACK_FADE.end(minecraft, frame == null ? 1.0F : frame.stackShare);
        }
    }

    public static void cutBehind(LostTalesUiHitBox box, float opacity) {
        if (box != null) {
            LostTalesGuiRegionBlur.getInstance().cutFramedRegion(box.left,
                    box.top, box.left + box.width, box.top + box.height,
                    WindowPlacement.FRAME_WIDTH, opacity);
            clearDepth(box);
        }
    }

    private static void clearDepth(LostTalesUiHitBox box) {
        float ring = WindowPlacement.FRAME_WIDTH;
        boolean clipped = LostTalesUiClip.beginLocal(Minecraft.getMinecraft(),
                (float)box.left - ring, (float)box.top - ring,
                (float)(box.left + box.width) + ring,
                (float)(box.top + box.height) + ring);
        if (!clipped) {
            return;
        }
        GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDepthMask(true);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        } finally {
            GL11.glPopAttrib();
            LostTalesUiClip.end(true);
        }
    }

    public static void softenBehind(LostTalesUiHitBox box, float opacity) {
        if (box != null) {
            LostTalesGuiRegionBlur.getInstance().drawFramedRegion(box.left,
                    box.top, box.left + box.width, box.top + box.height,
                    WindowPlacement.FRAME_WIDTH, opacity);
        }
    }

    static TabRow.Row rowOf(Window window, WindowFrame frame,
                            List<WindowPage> tabs) {
        TabRow.Row row = new TabRow.Row();
        row.tabs = tabs;
        row.selected = WindowFrame.activeTab(window, tabs);
        row.splitPartner = frame.splitOther != null && tabs.contains(frame.splitOther)
                ? frame.splitOther : null;
        for (WindowSplit split : window.splits()) {
            if (tabs.contains(split.first()) && tabs.contains(split.second())) {
                if (row.splitPairs.isEmpty()) {
                    row.splitPairs = new HashMap<WindowPage, WindowPage>();
                }
                row.splitPairs.put(split.first(), split.second());
                row.splitPairs.put(split.second(), split.first());
            }
        }
        row.rowBottom = (int)Math.floor(frame.tabRowBottom());
        row.rowBottomExact = frame.tabRowBottom();
        row.fractionX = (float)(frame.drawnLeft()
                - Math.floor(frame.drawnLeft()));
        row.fractionY = (float)(row.rowBottomExact - row.rowBottom);
        row.left = (int)Math.floor(frame.drawnLeft()) + 2;
        row.right = (int)Math.floor(frame.drawnLeft()) + (int)Math.round(
                frame.boxRight - frame.boxLeft) - 2;
        row.rightExact = Math.floor(frame.drawnLeft())
                + (frame.boxRight - frame.boxLeft) - 2;
        row.offsetX = 0;
        row.locked = window.isLocked();
        return row;
    }

    static void drawPage(Minecraft minecraft, WindowFrame frame,
                         LostTalesGuiAnimationSample shown, double pointerX,
                         double pointerY, double splitPointerX,
                         double splitPointerY, float partialTicks,
                         boolean depthTest) {
        drawPageSurface(minecraft, frame, shown);
        drawPageIn(minecraft, WindowPages.contentOf(frame.page), pageBox(frame),
                contentBox(frame),
                shown, pointerX, pointerY, partialTicks, depthTest);
        drawSplitPage(minecraft, frame, shown, splitPointerX, splitPointerY,
                partialTicks, depthTest);
    }

    public static void drawSplitPage(Minecraft minecraft, WindowFrame frame,
                                     LostTalesGuiAnimationSample shown,
                                     double pointerX, double pointerY,
                                     float partialTicks, boolean depthTest) {
        if (frame.split == null) {
            return;
        }
        if (frame.splitPage != null) {
            if (frame.page == null) {
                LostTalesUiHitBox box = splitPageBox(frame);
                LostTalesUiInk.fillRect((float)box.left, (float)box.top,
                        (float)(box.left + box.width), (float)(box.top + box.height),
                        WindowStyle.insetArgb(shown.getOpacity()
                                * WindowStyle.opacity(minecraft)));
            }
            drawPageIn(minecraft, WindowPages.contentOf(frame.splitPage),
                    splitPageBox(frame), contentBox(frame), shown, pointerX, pointerY,
                    partialTicks, depthTest);
        }
        drawDivider(minecraft, frame, shown);
    }

    private static void drawPageIn(Minecraft minecraft, PageContent content,
                                   LostTalesUiHitBox exact,
                                   LostTalesUiHitBox room,
                                   LostTalesGuiAnimationSample shown,
                                   double pointerX, double pointerY,
                                   float partialTicks, boolean depthTest) {
        if (content == null || exact == null) {
            return;
        }
        LostTalesUiHitBox whole = wholeBox(exact);
        float fractionX = (float)(exact.left - whole.left);
        float fractionY = (float)(exact.top - whole.top);
        boolean depth = depthTest && content.wantsDepthTest();
        GL11.glPushMatrix();
        if (depth) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        WindowLists.framedSides(exact.left <= room.left + 0.5D,
                exact.left + exact.width >= room.left + room.width - 0.5D);
        try {
            GL11.glTranslatef(fractionX, fractionY, 0.0F);
            content.draw(minecraft, whole, exact.left, exact.top,
                    Double.isNaN(pointerX) ? pointerX : pointerX - fractionX,
                    Double.isNaN(pointerY) ? pointerY : pointerY - fractionY,
                    partialTicks, Math.round(255.0F * shown.getOpacity()));
        } finally {
            WindowLists.framedSides(true, true);
            if (depth) {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
            }
            GL11.glPopMatrix();
        }
    }

    public static LostTalesUiHitBox contentBox(WindowFrame frame) {
        double left = frame.drawnLeft();
        double top = LostTalesDisplayPixels.snap(frame.historyTop());
        double bottom = frame.footTop();
        return new LostTalesUiHitBox(left, top, frame.boxRight - frame.boxLeft,
                Math.max(0.0D, bottom - top));
    }

    public static LostTalesUiHitBox pageBox(WindowFrame frame) {
        return frame.split == null ? contentBox(frame) : sideBox(frame, frame.splitFront);
    }

    public static LostTalesUiHitBox splitPageBox(WindowFrame frame) {
        return frame.splitPage == null ? null : sideBox(frame, frame.splitPage);
    }

    public static LostTalesUiHitBox otherSideBox(WindowFrame frame) {
        return frame.splitOther == null ? null : sideBox(frame, frame.splitOther);
    }

    public static boolean shows(WindowSplit split, WindowPage front) {
        WindowPage other = split == null ? null : split.other(front);
        return other != null && other.isAvailable() && WindowView.isShown(other);
    }

    public static LostTalesUiHitBox boxOfPage(WindowFrame frame, OtherPage page) {
        if (page == null) {
            return null;
        }
        if (page.equals(frame.page)) {
            return pageBox(frame);
        }
        return page.equals(frame.splitPage) ? splitPageBox(frame) : null;
    }

    public static LostTalesUiHitBox dividerBox(WindowFrame frame) {
        if (frame.split == null) {
            return null;
        }
        LostTalesUiHitBox room = contentBox(frame);
        if (frame.split.isStacked()) {
            double at = frame.split.dividerAt(room.top, room.top + room.height);
            return new LostTalesUiHitBox(room.left, at, room.width, WindowSplit.DIVIDER);
        }
        double at = frame.split.dividerAt(room.left, room.left + room.width);
        return new LostTalesUiHitBox(at, room.top, WindowSplit.DIVIDER, room.height);
    }

    private static LostTalesUiHitBox sideBox(WindowFrame frame, WindowPage side) {
        LostTalesUiHitBox room = contentBox(frame);
        double[] box = frame.split.box(side.equals(frame.split.first()), room.left,
                room.top, room.left + room.width, room.top + room.height);
        return new LostTalesUiHitBox(box[0], box[1], box[2] - box[0], box[3] - box[1]);
    }

    public static LostTalesUiHitBox wholeBox(LostTalesUiHitBox exact) {
        return new LostTalesUiHitBox(Math.floor(exact.left),
                Math.floor(exact.top), exact.width, exact.height);
    }

    private static void drawDivider(Minecraft minecraft, WindowFrame frame,
                                    LostTalesGuiAnimationSample shown) {
        LostTalesUiHitBox divider = dividerBox(frame);
        if (divider == null) {
            return;
        }
        int alpha = Math.round(255.0F * shown.getOpacity());
        if (frame.split.isStacked()) {
            float y = (float)(divider.top + WindowSplit.DIVIDER / 2);
            LostTalesUiRules.drawRule((float)divider.left,
                    (float)(divider.left + divider.width), y, y + 1.0F, alpha);
        } else {
            float x = (float)(divider.left + WindowSplit.DIVIDER / 2);
            LostTalesUiRules.drawStandingRule(x, x + 1.0F, (float)divider.top,
                    (float)(divider.top + divider.height), alpha);
        }
    }

    public static void drawPageSurface(Minecraft minecraft, WindowFrame frame,
                                       LostTalesGuiAnimationSample opening) {
        if (minecraft == null || frame == null || !frame.drawn
                || opening == null) {
            return;
        }
        LostTalesUiHitBox page = contentBox(frame);
        float left = (float)page.left;
        float right = (float)(page.left + page.width);
        float top = (float)page.top;
        float bottom = (float)(page.top + page.height);
        int surface = WindowStyle.insetArgb(opening.getOpacity()
                * WindowStyle.opacity(minecraft));
        frame.contentEdge.first(surface);
        frame.contentShade.clear();
        LostTalesUiInk.fillRect(left, top, right, bottom, surface);
        fillFrameSides(left, right, top, bottom, surface, surface);
    }

    public static void drawBottomRule(Minecraft minecraft, WindowFrame frame,
                                      LostTalesGuiAnimationSample opening) {
        if (minecraft == null || frame == null || !frame.drawn
                || opening == null) {
            return;
        }
        float left = (float)frame.drawnLeft();
        float right = left + (float)(frame.boxRight - frame.boxLeft);
        float top = (float)frame.drawnBaseline()
                + WindowPlacement.lineHeight(minecraft);
        LostTalesUiInk.fillRect(left, top, right, top + 1.0F, LostTalesUiInk.argb(
                LostTalesUiTheme.secondaryRgb(),
                Math.round(WindowStyle.INSET_ALPHA
                        * WindowStyle.opacity(minecraft)
                        * opening.getOpacity())));
        LostTalesUiRules.drawRule(left, right, top, top + 1.0F,
                Math.round(255.0F * opening.getOpacity()));
    }

    public static void drawFrameSurface(Minecraft minecraft,
                                        WindowFrame frame,
                                        LostTalesGuiAnimationSample opening) {
        if (minecraft == null || frame == null || !frame.drawn
                || opening == null) {
            return;
        }
        int ring = WindowPlacement.FRAME_WIDTH;
        int beside = frame.tabBar.drawnStripArgb;
        int besideTools = frame.tabBar.drawnToolArgb;
        float left = (float)frame.drawnLeft();
        float right = left + (float)(frame.boxRight - frame.boxLeft);
        float top = (float)(frame.boxTop + frame.motionY);
        float stripRule = (float)frame.tabRowBottom() - 1.0F;
        float historyTop = (float)frame.historyTop();
        LostTalesUiInk.fillRect(left - ring + 1, top - ring, right + ring - 1,
                top - ring + 1, beside);
        LostTalesUiInk.fillRect(left - ring, top - ring + 1, right + ring, top,
                beside);
        fillFrameSides(left, right, top, stripRule, beside, beside);
        fillFrameSides(left, right, stripRule, historyTop, besideTools,
                besideTools);
    }

    private static void fillFrameSides(float left, float right, float from,
                                       float to, int leftArgb,
                                       int rightArgb) {
        int ring = WindowPlacement.FRAME_WIDTH;
        LostTalesUiInk.fillRect(left - ring, from, left, to, leftArgb);
        LostTalesUiInk.fillRect(right, from, right + ring, to, rightArgb);
    }

    public static void drawFrameEdges(Minecraft minecraft, WindowFrame frame,
                                      LostTalesGuiAnimationSample opening) {
        if (minecraft == null || frame == null || !frame.drawn
                || opening == null || frame.isFilledByPage()) {
            return;
        }
        float left = (float)frame.drawnLeft();
        LostTalesUiWindowFrame.drawEdgesAbove(left,
                (float)(frame.boxTop + frame.motionY),
                left + (float)(frame.boxRight - frame.boxLeft),
                (float)(frame.boxBottom + frame.motionY),
                (float)frame.barTop(),
                Math.round(255.0F * opening.getOpacity()));
    }

    public static LostTalesUiHitBox filledCut(WindowFrame frame) {
        if (frame == null || !frame.isFilledByPage()) {
            return null;
        }
        LostTalesUiHitBox box = frame.drawnBox();
        int ring = WindowPlacement.FRAME_WIDTH;
        return new LostTalesUiHitBox(box.left - ring, box.top,
                box.width + 2 * ring, box.height);
    }

    public static void drawFilledRing(Minecraft minecraft, WindowFrame frame,
                                      LostTalesGuiAnimationSample opening) {
        if (minecraft == null || frame == null || !frame.drawn
                || opening == null || !frame.isFilledByPage()) {
            return;
        }
        LostTalesUiHitBox box = frame.drawnBox();
        int ring = WindowPlacement.FRAME_WIDTH;
        float left = (float)box.left;
        float right = (float)(box.left + box.width);
        float top = (float)box.top;
        float bottom = (float)(box.top + box.height);
        LostTalesGuiRegionBlur blur = LostTalesGuiRegionBlur.getInstance();
        blur.drawFramedBand(left - ring, top - ring, right + ring, top,
                top - ring, bottom + ring, null, opening.getOpacity());
        blur.drawFramedBand(left - ring, bottom, right + ring, bottom + ring,
                top - ring, bottom + ring, null, opening.getOpacity());
        fillRingRow(frame, top, left - ring + 1, right + ring - 1,
                top - ring, top - ring + 1);
        fillRingRow(frame, top, left - ring, right + ring, top - ring + 1,
                top);
        fillRingRow(frame, bottom - 1.0F, left - ring, right + ring, bottom,
                bottom + ring - 1);
        fillRingRow(frame, bottom - 1.0F, left - ring + 1, right + ring - 1,
                bottom + ring - 1, bottom + ring);
        LostTalesUiWindowFrame.drawEdges(left, top, right, bottom,
                Math.round(255.0F * opening.getOpacity()));
    }

    private static void fillRingRow(WindowFrame frame, float y, float from,
                                    float to, float top, float bottom) {
        if (y < frame.tabRowBottom() - 1.0D) {
            LostTalesUiInk.fillRect(from, top, to, bottom,
                    frame.tabBar.drawnStripArgb);
            return;
        }
        if (y < frame.historyTop() || y >= frame.footTop()
                || frame.contentEdge.isEmpty()) {
            LostTalesUiInk.fillRect(from, top, to, bottom,
                    frame.tabBar.drawnToolArgb);
            return;
        }
        frame.contentEdge.fill(from, to, top, bottom);
        frame.contentShade.fill(from, to, top, bottom);
    }
}
