package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiButton;
import com.ninuna.losttales.gui.style.LostTalesUiButtonMotion;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.lwjgl.input.Mouse;

final class BorderlessDent {
    enum Part { EXIT }

    private static final int EDGE = WindowStyle.EDGE_GAP;
    private static final int EXIT_WIDTH =
            LostTalesUiSheet.FULLSCREEN_EXIT.getWidth();
    private static final int EXIT_HEIGHT =
            LostTalesUiSheet.FULLSCREEN_EXIT.getHeight();
    private static final int SLACK = 2;
    static final int WIDTH = TabRow.DENT_BORDER + EDGE + EXIT_WIDTH + EDGE
            + TabRow.DENT_BORDER;

    private static final class Dent {
        final LostTalesUiButtonMotion exitMotion =
                new LostTalesUiButtonMotion(LostTalesUiButtonMotion.Character.LIFT);
        LostTalesUiHitBox box;
        LostTalesUiHitBox exit;
    }

    private final Map<String, Dent> dents = new HashMap<String, Dent>();

    private Dent dentOf(String windowId) {
        Dent dent = this.dents.get(windowId);
        if (dent == null) {
            dent = new Dent();
            this.dents.put(windowId, dent);
        }
        return dent;
    }

    void beginFrame() {
        Iterator<Map.Entry<String, Dent>> each = this.dents.entrySet().iterator();
        while (each.hasNext()) {
            Map.Entry<String, Dent> entry = each.next();
            if (!Borderless.isOn(WindowLayout.window(entry.getKey()))) {
                each.remove();
            } else {
                entry.getValue().box = null;
            }
        }
    }

    void draw(WindowFrame frame, Window window, Part under, float share,
              PointerRegions regions) {
        int alpha = Math.round(255.0F * share);
        Dent dent = dentOf(window.getId());
        if (alpha < LostTalesUiInk.MIN_VISIBLE_ALPHA) {
            dent.box = null;
            return;
        }
        LostTalesUiHitBox drawn = frame.drawnBox();
        int left = (int)Math.floor(drawn.left)
                + LostTalesUiInk.centredStart((int)Math.floor(drawn.width), WIDTH);
        int top = (int)Math.floor(drawn.top);
        dent.box = new LostTalesUiHitBox(left, top, WIDTH, TabRow.DENT_HEIGHT);
        int surface = Math.round(alpha * WindowStyle.opacity(
                net.minecraft.client.Minecraft.getMinecraft()));
        TabRow.drawDentShape(left, left + WIDTH, top, alpha, surface);
        long now = System.nanoTime();
        boolean pressed = Mouse.isButtonDown(0);
        int exitX = left + TabRow.DENT_BORDER + EDGE;
        int exitY = top + Math.floorDiv(TabRow.DENT_BODY_HEIGHT
                - EXIT_HEIGHT, 2);
        dent.exit = new LostTalesUiHitBox(exitX, exitY, EXIT_WIDTH,
                EXIT_HEIGHT).grown(SLACK);
        LostTalesUiInk.beginContent();
        boolean onExit = under == Part.EXIT;
        dent.exitMotion.advance(now, onExit, onExit, onExit && pressed);
        LostTalesUiButton.drawGlyph(LostTalesUiSheet.FULLSCREEN_EXIT,
                LostTalesUiSheet.FULLSCREEN_EXIT_HOVER, dent.exitMotion,
                exitX, exitY, alpha);
        regions.add(left, top, left + WIDTH, top + TabRow.DENT_HEIGHT);
    }

    Hit hitAt(double x, double y) {
        for (Map.Entry<String, Dent> entry : this.dents.entrySet()) {
            Dent dent = entry.getValue();
            if (dent.box == null || !dent.box.contains(x, y)) {
                continue;
            }
            Part part = dent.exit != null && dent.exit.contains(x, y)
                    ? Part.EXIT : null;
            return new Hit(entry.getKey(), part);
        }
        return null;
    }

    static final class Hit {
        final String windowId;
        final Part part;

        Hit(String windowId, Part part) {
            this.windowId = windowId;
            this.part = part;
        }
    }
}
