package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import java.util.List;

public abstract class ScreenPart {
    public interface Maker {
        ScreenPart make(WindowScreen screen);
    }

    protected final WindowScreen screen;

    protected ScreenPart(WindowScreen screen) {
        this.screen = screen;
    }

    public void opening(OtherPage forPage) {}

    public void beforeInit() {}

    public void init() {}

    public void opened() {}

    public boolean chatKey(boolean command) {
        return false;
    }

    public void tick() {}

    public void closed() {}

    public String typedWindowId() {
        return null;
    }

    public String inputWindowId() {
        return null;
    }

    public Window keyWindow() {
        return null;
    }

    public boolean hasField() {
        return false;
    }

    public LostTalesUiHitBox tipTarget(String tip) {
        return null;
    }


    public boolean insertText(String token) {
        return false;
    }

    public BarLead.Face identityFace(WindowPage tab) {
        return null;
    }

    public boolean pressIdentity(WindowPage tab, SubWindowAnchor anchor) {
        return false;
    }

    public boolean identityMenuOut(WindowPage tab) {
        return false;
    }

    public boolean drawIdentityCard(WindowPage tab, int mouseX, int mouseY) {
        return false;
    }

    public boolean selectWindow(Window window) {
        return false;
    }

    public boolean selectTab(WindowPage tab) {
        return false;
    }

    public boolean closeTab(WindowPage tab) {
        return false;
    }

    public boolean closeWindow(Window window) {
        return false;
    }

    public void windowsMoved() {}

    public void addEveryPage(List<MenuWindow.Entry> entries, String filter) {}

    public TabMark restorableMark() {
        return TabMark.NONE;
    }

    public String newPageTip() {
        return null;
    }

    public boolean walkSearch(Window window, boolean forward) {
        return false;
    }

    public boolean keyOverAll(LostTalesKeyPress press) {
        return false;
    }

    public void keyPassing(LostTalesKeyPress press) {}

    public boolean keyForTypedWindow(LostTalesKeyPress press) {
        return false;
    }

    public boolean keyShortcut(LostTalesKeyPress press) {
        return false;
    }

    public boolean keyIntoSubWindow(SubWindow front, LostTalesKeyPress press) {
        return false;
    }

    public boolean keyTyped(LostTalesKeyPress press) {
        return false;
    }

    public WindowHover hoverOverAll(double x, double y) {
        return null;
    }

    public WindowHover hoverUnderRows(double x, double y) {
        return null;
    }

    public WindowHover hoverInWindows(double x, double y) {
        return null;
    }

    public void hovered(WindowHover hover) {}

    public String tipFor(WindowHover hover) {
        return null;
    }

    public boolean pressSubWindow(WindowHover press, double x, double y,
                                  int button) {
        return false;
    }

    public boolean pressControl(WindowHover press, double x, double y,
                                int mouseX, int mouseY, int button) {
        return false;
    }

    public void pressWindows(WindowHover press, double x, double y,
                             int mouseX, int mouseY, int button) {}

    public boolean wheel(WindowHover under, double x, double y, int lines) {
        return false;
    }

    public void beginFrame() {}

    public void beforeHover() {}

    public void beforeWindows(double pointerX, double pointerY) {}

    public boolean drawWindow(Window window,
                              LostTalesGuiAnimationSample shown) {
        return false;
    }

    public void searchWindow(Window window, WindowFrame frame) {}

    public void drawBeside(Window window, WindowFrame frame, WindowPage tab,
                           LostTalesUiHitBox box,
                           LostTalesGuiAnimationSample shown) {}

    public void scrollBeside(WindowFrame frame, int lines) {}

    public void drawWindowFoot(Window window, WindowFrame frame,
                               LostTalesGuiAnimationSample shown,
                               int mouseX, int mouseY) {}

    public void afterWindows() {}

    public boolean reopen(SubWindowPlaces.Reopening open) {
        return false;
    }

    public void drawLiveBar(double pointerX, double pointerY) {}

    public void drawUnderSubWindows(boolean empty, boolean typing,
                                    double pointerX, double pointerY) {}

    public void drawOverSubWindows(boolean typing, double pointerX,
                                   double pointerY, int mouseX, int mouseY) {}

    public boolean serverCompletions(String[] completions) {
        return false;
    }

    public boolean send(String text) {
        return false;
    }

    public boolean confirmClicked(boolean result, int id) {
        return false;
    }
}
