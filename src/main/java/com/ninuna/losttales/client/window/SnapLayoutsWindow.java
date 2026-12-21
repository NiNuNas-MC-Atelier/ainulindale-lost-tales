package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.List;
import net.minecraft.client.Minecraft;

final class SnapLayoutsWindow extends SubWindowContent {
    static final SubWindowKind KIND = SubWindowKind.register("snap_layouts",
            "gui.losttales.window.sub.snap_layouts");
    static final int COLUMNS = 3;
    static final long OPEN_NANOS = 400L * 1000000L;
    static final long CLOSE_NANOS = 200L * 1000000L;

    private String windowId;
    private boolean byPointer;
    private boolean byKeys;
    private int keyZone = -1;
    private int screenWidth;
    private int screenHeight;
    private int measured = -1;
    private LostTalesUiHitBox drawnBox;

    void bind(int screenWidth, int screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    void aim(String windowId, boolean byPointer, boolean byKeys) {
        this.windowId = windowId;
        this.byPointer = byPointer;
        this.byKeys = byKeys;
        this.keyZone = byKeys ? 0 : -1;
    }

    String windowId() {
        return this.windowId;
    }

    boolean goesWithPointer() {
        return this.byPointer;
    }

    boolean isByKeys() {
        return this.byKeys;
    }

    void hold() {
        this.byPointer = false;
    }

    @Override
    public LostTalesUiSheet stripIcon() {
        return LostTalesUiSheet.FULLSCREEN;
    }

    @Override
    public Object sessionState() {
        return this.byPointer ? null : this.windowId;
    }

    private List<Window.ScreenFill[]> layouts() {
        return SnapLayouts.offered(Minecraft.getMinecraft(), this.screenWidth,
                this.screenHeight);
    }

    private int count() {
        List<Window.ScreenFill[]> layouts = layouts();
        return SnapLayouts.suggestedFor(layouts, this.windowId).size()
                + layouts.size();
    }

    boolean takeNewSize() {
        int count = count();
        boolean changed = count != this.measured;
        this.measured = count;
        return changed;
    }

    private SnapLayouts.Panel panel(double left, double top) {
        List<Window.ScreenFill[]> layouts = layouts();
        if (layouts.isEmpty()) {
            return null;
        }
        return SnapLayouts.lay(SnapLayouts.suggestedFor(layouts,
                this.windowId), layouts, COLUMNS, left, top,
                this.screenWidth, this.screenHeight);
    }

    private SnapLayouts.Panel drawnPanel() {
        return this.drawnBox == null ? null
                : panel(this.drawnBox.left, this.drawnBox.top);
    }

    @Override
    public int naturalWidth() {
        return SnapLayouts.panelWidth(count(), COLUMNS);
    }

    @Override
    public int naturalHeight(int width) {
        return SnapLayouts.panelHeight(count(), COLUMNS,
                SnapLayouts.thumbHeight(this.screenWidth, this.screenHeight));
    }

    @Override
    public int minWidth() {
        return naturalWidth();
    }

    @Override
    public int minHeight() {
        return naturalHeight(naturalWidth());
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     int alpha, int surfaceAlpha) {
        this.drawnBox = box;
        SnapLayouts.Panel panel = panel(box.left, box.top);
        if (panel == null) {
            return;
        }
        int pointed = panel.zoneAt(pointerX, pointerY);
        boolean clipped = beginClip(minecraft, clipX, clipY, box.width,
                box.height);
        try {
            SnapLayouts.drawZones(minecraft, panel,
                    pointed >= 0 ? pointed : this.keyZone, alpha,
                    surfaceAlpha);
        } finally {
            endClip(clipped);
        }
    }

    @Override
    public boolean pressed(WindowHover hover, double x, double y, int button) {
        hold();
        SnapLayouts.Panel panel = drawnPanel();
        if (button == 0 && panel != null) {
            take(panel, panel.zoneAt(x, y));
        }
        return true;
    }

    void step(SnapKeys.Direction direction) {
        SnapLayouts.Panel panel = drawnPanel();
        if (panel != null) {
            this.keyZone = panel.step(this.keyZone, direction);
        }
    }

    void takeKeyZone() {
        take(drawnPanel(), this.keyZone);
    }

    private void take(SnapLayouts.Panel panel, int zone) {
        WindowScreen screen = WindowScreen.current();
        Window window = WindowLayout.window(this.windowId);
        if (panel != null && zone >= 0 && screen != null && window != null) {
            screen.snapFromLayouts(window, panel.fillOf(zone),
                    panel.layoutOf(zone), panel.companionsOf(zone));
        }
    }
}
