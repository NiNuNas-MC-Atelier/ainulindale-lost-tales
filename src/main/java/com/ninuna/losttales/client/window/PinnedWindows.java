package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.gui.LostTalesHudFade;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiEasing;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiRegionBlur;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

public final class PinnedWindows {
    public interface ConversationPainter {
        void draw(Minecraft minecraft, Window window, int screenWidth,
                  int screenHeight, LostTalesGuiAnimationSample shown);
    }

    private static final long LIT_NANOS = 600L * 1000000L;

    private static ConversationPainter painter;
    private static final PointerRegions REGIONS = new PointerRegions();
    private static final List<OtherPage> SHOWN = new ArrayList<OtherPage>();
    private static final List<OtherPage> DRAWN = new ArrayList<OtherPage>();
    private static final Set<String> WITH_HUD = new HashSet<String>();
    private static final List<Window> FADING = new ArrayList<Window>();
    private static String reachedId;
    private static long reachedNanos;
    private static long closedNanos;
    private static boolean screenWasOpen;

    private PinnedWindows() {}

    public static void setConversationPainter(ConversationPainter drawn) {
        painter = drawn;
    }

    public static boolean standing(Minecraft minecraft) {
        return inWorld(minecraft)
                && !(minecraft.currentScreen instanceof WindowScreen);
    }

    private static boolean inWorld(Minecraft minecraft) {
        return minecraft != null && minecraft.theWorld != null
                && minecraft.thePlayer != null;
    }

    private static List<WindowPage> hudTabs(Window window) {
        List<WindowPage> tabs = new ArrayList<WindowPage>();
        for (WindowPage tab : window.getTabs()) {
            if (tab.isAvailable() && WindowLayout.isOnHud(tab)) {
                tabs.add(tab);
            }
        }
        return tabs;
    }

    public static boolean shows(WindowPage tab) {
        if (tab == null || !standing(Minecraft.getMinecraft())) {
            return false;
        }
        Window window = WindowLayout.windowOf(tab);
        if (window == null || !WindowLayout.isOnHud(tab)) {
            return false;
        }
        return tab.equals(WindowFrame.activeTab(window, hudTabs(window)));
    }

    static LostTalesGuiAnimationSample entrance(
            Window window, LostTalesGuiAnimationSample opening) {
        if (!window.isPinnedToHud() || hudTabs(window).isEmpty()) {
            return opening;
        }
        float base = restingStrength();
        return LostTalesGuiAnimationSample.SETTLED.withOpacity(
                base + (1.0F - base) * opening.getOpacity());
    }

    private static float restingStrength() {
        return Math.max(0.2F, Math.min(1.0F,
                LostTalesConfig.pinnedWindowOpacity / 100.0F));
    }

    private static boolean shownByScreen(Window window) {
        for (WindowPage tab : window.getTabs()) {
            if (WindowView.isShown(tab)) {
                return true;
            }
        }
        return false;
    }

    public static void render(Minecraft minecraft, float partialTicks) {
        settlePages();
        FADING.clear();
        if (!inWorld(minecraft)) {
            WITH_HUD.clear();
            return;
        }
        long now = System.nanoTime();
        boolean screenOpen = minecraft.currentScreen instanceof WindowScreen;
        if (screenOpen) {
            screenWasOpen = true;
            WITH_HUD.clear();
        } else {
            if (screenWasOpen) {
                screenWasOpen = false;
                closedNanos = now;
            }
            if (LostTalesHudFade.isWhole()) {
                WITH_HUD.clear();
            }
        }
        List<Window> under = new ArrayList<Window>();
        for (Window window : WindowLayout.hudWindows()) {
            if (screenOpen) {
                if (!shownByScreen(window)) {
                    WITH_HUD.add(window.getId());
                    FADING.add(window);
                }
            } else if (WITH_HUD.contains(window.getId())) {
                FADING.add(window);
            } else {
                under.add(window);
            }
        }
        if (minecraft.gameSettings.hideGUI) {
            FADING.clear();
            return;
        }
        if (under.isEmpty() && FADING.isEmpty()) {
            return;
        }
        LostTalesGuiRegionBlur.getInstance().capture(minecraft, partialTicks,
                LostTalesConfig.windowBackgroundBlur
                        && LostTalesConfig.enableGuiBackgroundBlur
                        ? (float)LostTalesConfig.guiBlurStrength : 0.0F);
        draw(minecraft, under, now, partialTicks);
    }

    public static void renderWithHud(Minecraft minecraft, float partialTicks) {
        if (!FADING.isEmpty() && inWorld(minecraft)) {
            draw(minecraft, new ArrayList<Window>(FADING), System.nanoTime(),
                    partialTicks);
        }
    }

    private static void draw(Minecraft minecraft, List<Window> windows,
                             long now, float partialTicks) {
        if (windows.isEmpty()) {
            return;
        }
        ScaledResolution resolution = new ScaledResolution(minecraft,
                minecraft.displayWidth, minecraft.displayHeight);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        if (depthTest) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        WindowView.beginPinnedPass();
        try {
            REGIONS.reset();
            for (Window window : windows) {
                drawWindow(minecraft, window, resolution.getScaledWidth(),
                        resolution.getScaledHeight(), strength(window, now),
                        partialTicks, depthTest);
            }
        } finally {
            WindowView.endPinnedPass();
            if (depthTest) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            }
        }
    }

    private static float strength(Window window, long now) {
        float base = restingStrength();
        if (!Motions.enabled()) {
            return base;
        }
        float lit = litShare(now - closedNanos);
        if (window.getId().equals(reachedId)) {
            lit = Math.max(lit, litShare(now - reachedNanos));
        }
        return base + (1.0F - base) * lit;
    }

    private static float litShare(long sinceNanos) {
        if (sinceNanos < 0L || sinceNanos >= LIT_NANOS) {
            return 0.0F;
        }
        return 1.0F - LostTalesGuiEasing.smoothStep(
                sinceNanos / (float)LIT_NANOS);
    }

    private static void drawWindow(Minecraft minecraft, Window window,
                                   int screenWidth, int screenHeight,
                                   float strength, float partialTicks,
                                   boolean depthTest) {
        List<WindowPage> tabs = WindowFrame.visibleTabs(window);
        if (tabs.isEmpty()) {
            return;
        }
        WindowFrame frame = WindowFrame.of(window);
        frame.stackShare = 1.0F;
        LostTalesGuiAnimationSample shown =
                LostTalesGuiAnimationSample.SETTLED.withOpacity(strength);
        WindowPage front = WindowFrame.activeTab(window, tabs);
        frame.advanceFill(Borderless.fillOf(window));
        frame.fillWithPage(WindowPlacement.filledBox(window, minecraft,
                screenWidth, screenHeight));
        boolean cut = false;
        try {
            if (front instanceof OtherPage) {
                WindowDrawing.layOutPage(minecraft, window, frame,
                        (OtherPage)front, screenWidth, screenHeight, shown);
            } else if (painter != null) {
                painter.draw(minecraft, window, screenWidth, screenHeight,
                        shown);
            } else {
                frame.drawn = false;
            }
            if (!frame.drawn) {
                return;
            }
            LostTalesUiHitBox filled = WindowDrawing.filledCut(frame);
            cut = filled != null && LostTalesUiClip.beginOuter(minecraft,
                    filled);
            boolean furniture = frame.contentShare() < 1.0F;
            if (furniture) {
                TabRow.Row row = WindowDrawing.rowOf(window, frame, tabs);
                row.bare = true;
                frame.tabBar.setToolStripHole(null);
                GL11.glPushMatrix();
                try {
                    GL11.glTranslatef(row.fractionX, row.fractionY, 0.0F);
                    frame.tabBar.draw(minecraft.fontRenderer, REGIONS, row,
                            WindowHover.AWAY, WindowHover.AWAY, strength);
                } finally {
                    GL11.glPopMatrix();
                }
                WindowDrawing.drawFrameSurface(minecraft, frame, shown);
            }
            if (frame.page != null) {
                PageContent content = frame.page.content();
                if (!SHOWN.contains(frame.page)) {
                    content.shown();
                }
                DRAWN.add(frame.page);
                if (frame.splitPage != null) {
                    if (!SHOWN.contains(frame.splitPage)) {
                        frame.splitPage.content().shown();
                    }
                    DRAWN.add(frame.splitPage);
                }
                WindowDrawing.drawPage(minecraft, frame, shown,
                        WindowHover.AWAY, WindowHover.AWAY, WindowHover.AWAY,
                        WindowHover.AWAY, partialTicks, depthTest);
            }
            if (furniture) {
                WindowDrawing.drawBottomRule(minecraft, frame, shown);
                WindowDrawing.drawFrameEdges(minecraft, frame, shown);
                WindowBar.drawBare(minecraft, frame, shown);
            }
        } finally {
            LostTalesUiClip.endOuter(cut);
        }
        WindowDrawing.drawFilledRing(minecraft, frame, shown);
    }

    private static void settlePages() {
        for (OtherPage page : SHOWN) {
            if (!DRAWN.contains(page)) {
                page.content().hidden();
            }
        }
        SHOWN.clear();
        SHOWN.addAll(DRAWN);
        DRAWN.clear();
    }

    public static void tick(Minecraft minecraft) {
        if (!standing(minecraft)) {
            return;
        }
        for (Window window : WindowLayout.hudWindows()) {
            List<WindowPage> tabs = hudTabs(window);
            WindowPage front = tabs.isEmpty() ? null
                    : WindowFrame.activeTab(window, tabs);
            PageContent content = WindowPages.contentOf(front);
            if (content == null) {
                continue;
            }
            content.tick();
            WindowSplit split = window.splitOf(front);
            WindowPage other = split == null ? null : split.other(front);
            PageContent beside = other == null || !tabs.contains(other) ? null
                    : WindowPages.contentOf(other);
            if (beside != null) {
                beside.tick();
            }
        }
    }

    private static Window reached(List<Window> pinned) {
        for (Window window : pinned) {
            if (window.getId().equals(reachedId)) {
                return window;
            }
        }
        return pinned.isEmpty() ? null : pinned.get(pinned.size() - 1);
    }

    public static boolean walkTabs(Minecraft minecraft, int step) {
        if (!standing(minecraft)) {
            return false;
        }
        Window window = reached(WindowLayout.hudWindows());
        if (window == null) {
            return false;
        }
        List<WindowPage> tabs = hudTabs(window);
        WindowPage from = WindowFrame.activeTab(window, tabs);
        WindowPage next = TabWalk.step(tabs, from, step);
        if (next != null && !next.equals(from)) {
            WindowLayout.setActiveTab(next);
        }
        reach(window);
        return true;
    }

    public static boolean stepWindow(Minecraft minecraft, int step) {
        if (!standing(minecraft)) {
            return false;
        }
        List<Window> pinned = WindowLayout.hudWindows();
        if (pinned.isEmpty()) {
            return false;
        }
        int at = pinned.indexOf(reached(pinned));
        reach(pinned.get(Math.floorMod(at + step, pinned.size())));
        return true;
    }

    private static void reach(Window window) {
        reachedId = window.getId();
        reachedNanos = System.nanoTime();
    }

    public static void clear() {
        DRAWN.clear();
        settlePages();
        WITH_HUD.clear();
        FADING.clear();
        reachedId = null;
        reachedNanos = 0L;
        closedNanos = 0L;
        screenWasOpen = false;
    }
}
