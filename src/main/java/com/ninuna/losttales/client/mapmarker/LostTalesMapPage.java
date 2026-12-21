package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.keybinding.LostTalesKeyBindings;
import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.client.window.PageOption;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiOrigin;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.PinnedWindows;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.client.window.ToolStrip;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiLayerFade;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import cpw.mods.fml.common.FMLLog;
import java.util.ArrayList;
import java.util.List;
import lotr.client.LOTRKeyHandler;
import lotr.common.network.LOTRPacketClientMQEvent;
import lotr.common.network.LOTRPacketHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class LostTalesMapPage extends PageContent {
    public static final String PAGE_ID = "map";
    private static final int AWAY = -100000;
    private static final ToolStrip.Panel LEGEND_PANEL = new ToolStrip.Panel(
            LostTalesUiSheet.MAP_MARKER, LostTalesUiSheet.MAP_MARKER_HOVER,
            "gui.losttales.map.legend.show", "gui.losttales.map.legend.hide");
    private static final String LOCATION = "location";
    private static final String WAYPOINT = "waypoint";
    private static final String MARK = "mark";
    private static final String TELEPORT = "teleport";
    private static final String ZOOM_OUT = "zoom_out";
    private static final String ZOOM_IN = "zoom_in";

    private LostTalesLotrMapGui map;
    private final LostTalesLotrMapStatics statics = new LostTalesLotrMapStatics();
    private final LostTalesMapViewMemory view = new LostTalesMapViewMemory();
    private final LostTalesUiLayerFade fade = new LostTalesUiLayerFade();
    private boolean hasKeys;
    private int pressedButtons;
    private long pressedMillis;

    public static boolean standsInWindow() {
        return LostTalesLotrMapLayout.canStandInWindow()
                && WindowPages.byId(PAGE_ID) != null;
    }

    public static GuiScreen screenOf(Minecraft minecraft) {
        GuiScreen screen = minecraft == null ? null : minecraft.currentScreen;
        if (!(screen instanceof WindowScreen)) {
            return screen;
        }
        WindowPages.Page page = WindowPages.byId(PAGE_ID);
        PageContent content = page == null ? null : page.content();
        LostTalesLotrMapGui shown = content instanceof LostTalesMapPage
                ? ((LostTalesMapPage)content).map : null;
        return shown != null ? shown : screen;
    }

    @Override
    public boolean isAvailable() {
        return standsInWindow();
    }


    @Override
    public boolean wantsDepthTest() {
        return true;
    }

    @Override
    public boolean holdsKeys() {
        return this.map != null && entered().hasFieldPrompt();
    }

    @Override
    public int tone() {
        return LostTalesColors.rgb(LostTalesColors.SEAFOAM);
    }

    @Override
    public ToolStrip.Panel panel() {
        return LEGEND_PANEL;
    }

    @Override
    public boolean isPanelOut() {
        return this.map != null && entered().isMapLegendOpen();
    }

    @Override
    public void togglePanel() {
        if (this.map != null) {
            entered().toggleMapLegend();
        }
    }

    @Override
    public void resetPanel() {
        if (isPanelOut()) {
            togglePanel();
        }
    }

    @Override
    public Settings.Place settingsPlace() {
        return Settings.Place.MAP;
    }

    @Override
    public List<PageOption> options() {
        List<LostTalesMapLegendCategory> categories =
                LostTalesMapLegendRegistry.getCategories();
        List<PageOption> options = new ArrayList<PageOption>(categories.size());
        for (LostTalesMapLegendCategory category : categories) {
            options.add(PageOption.toggle(category.getId(),
                    StatCollector.translateToLocal(
                            category.getTranslationKey()),
                    LostTalesMapLegendRegistry.isCategoryEnabled(
                            category.getId()),
                    LostTalesMapLegendGlyphs.of(category))
                    .inGroup("kinds", "gui.losttales.map.menu.show"));
        }
        return options;
    }

    @Override
    public boolean takeOption(String id) {
        LostTalesMapLegendRegistry.toggleCategory(id);
        if (this.map != null) {
            entered().onMapLegendFiltersChanged();
        }
        return true;
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.map",
                PageKeys.pageKey(PAGE_ID, "move",
                        PageKeys.DRAG, PageKeys.OR, Keyboard.KEY_W,
                        Keyboard.KEY_A, Keyboard.KEY_S, Keyboard.KEY_D),
                PageKeys.pageKey(PAGE_ID, "zoom", PageKeys.WHEEL),
                PageKeys.pageKey(PAGE_ID, "turn", PageKeys.RIGHT_DRAG),
                PageKeys.pageKey(PAGE_ID, "location",
                        LostTalesLotrMapGui.CURRENT_LOCATION_KEY),
                PageKeys.pageKey(PAGE_ID, "waypoint",
                        LostTalesLotrMapGui.CREATE_WAYPOINT_KEY),
                PageKeys.pageKey(PAGE_ID, "find",
                        LostTalesLotrMapGui.FIND_LOCATION_KEY),
                PageKeys.pageKey(PAGE_ID, "legend", legendKey()),
                PageKeys.pageKey(PAGE_ID, "travel", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "gather", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "edit", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "stack", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "yes",
                        Keyboard.KEY_RETURN, PageKeys.OR, Keyboard.KEY_Y),
                PageKeys.pageKey(PAGE_ID, "no",
                        Keyboard.KEY_ESCAPE, PageKeys.OR, Keyboard.KEY_N),
                PageKeys.pageKey(PAGE_ID, "destinations",
                        Keyboard.KEY_LEFT, PageKeys.OR, Keyboard.KEY_RIGHT),
                PageKeys.pageKey(PAGE_ID, "mark", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "mark_change", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "teleport", PageKeys.CLICK));
    }

    private static Integer legendKey() {
        int code = LostTalesKeyBindings.getModifierKeyBinding().getKeyCode();
        return Integer.valueOf(code > 0 ? code : Keyboard.KEY_LMENU);
    }

    @Override
    public String searchPrompt() {
        return StatCollector.translateToLocal("gui.losttales.map.search");
    }

    @Override
    public void search(String words) {
        if (this.map != null) {
            entered().findPlaces(words);
        }
    }

    @Override
    public int found() {
        return this.map == null ? -1 : entered().placesFound();
    }

    @Override
    public boolean searchKey(int keyCode) {
        if (this.map == null) {
            return false;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            entered().walkPlaces(keyCode == Keyboard.KEY_UP ? -1 : 1);
            return true;
        }
        return keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER;
    }

    @Override
    public List<BarItem> barItems() {
        List<BarItem> items = new ArrayList<BarItem>(9);
        boolean inMiddleEarth = this.map != null && entered().isInMiddleEarth();
        String away = StatCollector.translateToLocal(
                "gui.losttales.map.control.why.away");
        String location = StatCollector.translateToLocal(
                "gui.losttales.map.control.location");
        BarItem locationItem = BarItem.button(LOCATION, location,
                new ItemStack(Items.compass)).tip(WindowBar.withKey(location,
                LostTalesLotrMapGui.CURRENT_LOCATION_KEY));
        items.add(inMiddleEarth ? locationItem : locationItem.unavailable(away));
        String waypoint = StatCollector.translateToLocal(
                "gui.losttales.map.control.waypoint.short");
        BarItem waypointItem = BarItem.button(WAYPOINT, waypoint,
                new ItemStack(Items.sign)).tip(WindowBar.withKey(
                StatCollector.translateToLocal(
                        "gui.losttales.map.control.waypoint"),
                LostTalesLotrMapGui.CREATE_WAYPOINT_KEY));
        items.add(inMiddleEarth ? waypointItem : waypointItem.unavailable(away));
        if (this.map != null && entered().offersMarks()) {
            items.add(markItem(inMiddleEarth, away));
        }
        if (this.map != null && entered().isPlayerOp) {
            String teleport = StatCollector.translateToLocal(
                    "gui.losttales.map.control.teleport");
            items.add(BarItem.button(TELEPORT, teleport,
                    new ItemStack(Items.ender_pearl)).tip(WindowBar.withKey(
                    StatCollector.translateToLocal(
                            "gui.losttales.map.control.teleport.tip"),
                    LOTRKeyHandler.keyBindingMapTeleport.getKeyCode()))
                    .lit(entered().isTeleportArmed()));
        }
        if (this.map != null && entered().isMarkArmed()) {
            items.add(BarItem.words(StatCollector.translateToLocal(
                    entered().isMovingMark()
                            ? "gui.losttales.map.mark.where_moved"
                            : "gui.losttales.map.mark.where")));
        }
        String cursor = this.map == null ? "" : entered().cursorWords();
        if (cursor.length() > 0) {
            items.add(BarItem.words(cursor));
        }
        String[] dates = LostTalesLotrMapCalendar.describe();
        if (dates.length > 0) {
            items.add(BarItem.words(dates[Math.min(1, dates.length - 1)]));
        }
        String zoom = StatCollector.translateToLocal(
                "gui.losttales.map.control.zoom_out");
        items.add(BarItem.glyph(ZOOM_OUT, LostTalesUiSheet.MINUS,
                LostTalesUiSheet.MINUS_LIT, zoom + " ("
                + StatCollector.translateToLocal("gui.losttales.map.control.wheel")
                + ")"));
        String zoomIn = StatCollector.translateToLocal(
                "gui.losttales.map.control.zoom_in");
        items.add(BarItem.glyph(ZOOM_IN, LostTalesUiSheet.PLUS,
                LostTalesUiSheet.PLUS_LIT, zoomIn + " ("
                + StatCollector.translateToLocal("gui.losttales.map.control.wheel")
                + ")"));
        return items;
    }

    private BarItem markItem(boolean inMiddleEarth, String away) {
        BarItem item = BarItem.button(MARK, StatCollector.translateToLocal(
                "gui.losttales.map.control.mark"), new ItemStack(Blocks.torch))
                .tip(StatCollector.translateToLocal(
                        "gui.losttales.map.control.mark.tip"))
                .lit(entered().isMarkArmed());
        if (!inMiddleEarth) {
            return item.unavailable(away);
        }
        String refusal = entered().isMarkArmed() ? null : entered().markRefusal();
        return refusal == null ? item : item.unavailable(refusal);
    }

    @Override
    public void barPressed(String id, int offer) {
        if (this.map == null) {
            return;
        }
        if (LOCATION.equals(id)) {
            entered().focusCurrentLocation();
        } else if (WAYPOINT.equals(id)) {
            entered().openWaypointPrompt();
        } else if (MARK.equals(id)) {
            entered().toggleMarkPlacing();
        } else if (TELEPORT.equals(id)) {
            entered().toggleTeleport();
        } else if (ZOOM_OUT.equals(id)) {
            entered().zoomStep(-1);
        } else if (ZOOM_IN.equals(id)) {
            entered().zoomStep(1);
        }
    }

    LostTalesMapViewMemory viewMemory() {
        return this.view;
    }

    boolean hasKeys() {
        return this.hasKeys;
    }

    void mapKeyPressed() {
        WindowScreen screen = WindowScreen.current();
        if (screen != null) {
            screen.turnTo(tab());
        }
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        LostTalesLotrMapGui gui = mapIn(minecraft, box);
        if (gui == null) {
            return;
        }
        gui.setFollowing(PinnedWindows.standing(minecraft));
        boolean pointed = !Double.isNaN(pointerX) && !Double.isNaN(pointerY)
                && (this.pressedButtons != 0 || !Mouse.isButtonDown(0));
        int x = pointed ? local(pointerX, box.left) : AWAY;
        int y = pointed ? local(pointerY, box.top) : AWAY;
        boolean fading = alpha < 255 && this.fade.begin(minecraft, clipX,
                clipY, box.width, box.height);
        LostTalesLotrMapLayout.beginWindow(clipX, clipY, gui.height);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_SCISSOR_BIT
                | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(box.left, box.top, 0.0D);
            LostTalesGuiOrigin.mark();
            gui.drawScreen(x, y, partialTicks);
        } finally {
            LostTalesGuiOrigin.unmark();
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            LostTalesLotrMapLayout.endWindow();
            if (fading) {
                this.fade.end(minecraft, Math.max(0, alpha) / 255.0F);
            }
        }
    }

    // Laid out once, then only given new edges. Laying it out again would put it back over the
    // player.
    private LostTalesLotrMapGui mapIn(Minecraft minecraft,
                                      LostTalesUiHitBox box) {
        int width = (int)box.width;
        int height = (int)box.height;
        if (minecraft == null || width <= 0 || height <= 0) {
            return null;
        }
        this.statics.enter();
        if (this.map == null) {
            this.map = new LostTalesLotrMapGui();
            entered().embedIn(this);
            entered().setWorldAndResolution(minecraft, width, height);
        } else if (entered().width != width || entered().height != height) {
            entered().width = width;
            entered().height = height;
        }
        return this.map;
    }

    private LostTalesLotrMapGui entered() {
        this.statics.enter();
        return this.map;
    }

    private static int local(double at, double origin) {
        return (int)Math.floor(at - origin);
    }

    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        return this.map != null && entered().isPointerOverInteractable(
                local(x, box.left), local(y, box.top));
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        if (this.map == null || button < 0 || button > 15) {
            return false;
        }
        this.pressedButtons |= 1 << button;
        this.pressedMillis = Minecraft.getSystemTime();
        entered().mouseClicked(local(x, box.left), local(y, box.top), button);
        return true;
    }

    @Override
    public void mouseDragged(Minecraft minecraft, LostTalesUiHitBox box,
                             double x, double y, int button) {
        if (this.map != null) {
            entered().mouseClickMove(local(x, box.left), local(y, box.top),
                    button, Minecraft.getSystemTime() - this.pressedMillis);
        }
    }

    @Override
    public void mouseReleased(Minecraft minecraft, LostTalesUiHitBox box,
                              double x, double y, int button) {
        if (button >= 0 && button <= 15) {
            this.pressedButtons &= ~(1 << button);
        }
        if (this.map != null) {
            entered().mouseMovedOrUp(local(x, box.left), local(y, box.top),
                    button);
        }
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        return this.map != null && lines != 0 && entered().wheelAt(
                local(x, box.left), local(y, box.top), lines < 0 ? 120 : -120);
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.map == null) {
            return false;
        }
        WindowScreen screen = WindowScreen.current();
        if (keyCode == LostTalesLotrMapGui.FIND_LOCATION_KEY
                && !entered().hasFieldPrompt() && screen != null) {
            screen.openSearchFor(tab());
            return true;
        }
        entered().keyTyped(typedChar, keyCode);
        return true;
    }

    @Override
    public void tick() {
        if (this.map != null) {
            entered().updateScreen();
        }
    }

    @Override
    public void focusChanged(boolean held) {
        this.hasKeys = held;
    }

    // LOTR counts opening the map toward its quests. In a window it's told here.
    @Override
    public void shown() {
        if (PinnedWindows.standing(Minecraft.getMinecraft())) {
            return;
        }
        try {
            LOTRPacketHandler.networkWrapper.sendToServer(
                    new LOTRPacketClientMQEvent(
                            LOTRPacketClientMQEvent.ClientMQEvent.MAP));
        } catch (RuntimeException | LinkageError changed) {
            FMLLog.warning("[%s] LOTR refused the map's opened event (%s)",
                    LostTalesMetaData.MOD_ID, changed);
        }
    }

    @Override
    public void hidden() {
        if (this.map != null) {
            entered().onGuiClosed();
            this.map = null;
            this.statics.leave();
        }
        this.fade.release();
        this.pressedButtons = 0;
        this.hasKeys = false;
    }
}
