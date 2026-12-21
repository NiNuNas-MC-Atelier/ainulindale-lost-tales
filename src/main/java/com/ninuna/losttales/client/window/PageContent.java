package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;

public abstract class PageContent {
    private final PageAnswer answer = new PageAnswer();
    private OtherPage tab;

    public final OtherPage tab() {
        return this.tab;
    }

    final void attach(OtherPage tab) {
        this.tab = tab;
    }

    public final PageAnswer lastAnswer() {
        return this.answer;
    }

    protected final void sayDone(String words) {
        this.answer.say(words, PageAnswer.Kind.DONE, System.nanoTime());
    }

    protected final void sayRefused(String words) {
        this.answer.say(words, PageAnswer.Kind.REFUSED, System.nanoTime());
    }

    protected final void sayWorking(String words) {
        this.answer.say(words, PageAnswer.Kind.WORKING, System.nanoTime());
    }

    protected final void sayFault(String words) {
        this.answer.say(words, PageAnswer.Kind.FAULT, System.nanoTime());
    }

    protected final void clearAnswer() {
        this.answer.clear();
    }

    public boolean answersLine(String key) {
        return false;
    }

    public void answerLine(String key, String words) {
        sayRefused(words);
    }
    public String tabTitle() {
        return "";
    }

    public int tone() {
        return LostTalesUiInk.IVORY;
    }

    public ToolStrip.Panel panel() {
        return null;
    }

    public boolean isPanelOut() {
        return false;
    }

    public void togglePanel() {}

    public void resetPanel() {}

    public List<PageOption> options() {
        return Collections.emptyList();
    }

    public boolean takeOption(String id) {
        return true;
    }

    public Settings.Place settingsPlace() {
        return null;
    }

    public List<PageKeys.Area> keyAreas() {
        return Collections.emptyList();
    }

    public String searchPrompt() {
        return "";
    }

    public void search(String words) {}

    public int found() {
        return -1;
    }

    public boolean searchKey(int keyCode) {
        return false;
    }

    public List<BarItem> barItems() {
        return Collections.emptyList();
    }

    public void barPressed(String id, int offer) {}

    public abstract void draw(Minecraft minecraft, LostTalesUiHitBox box,
                              double clipX, double clipY, double pointerX,
                              double pointerY, float partialTicks, int alpha);

    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        return false;
    }

    public String tipAt(LostTalesUiHitBox box, double x, double y) {
        return "";
    }

    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        return false;
    }

    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        return false;
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        return false;
    }

    public void tick() {}

    public boolean isAvailable() {
        return true;
    }

    public String findHeading() {
        return "";
    }

    public List<MenuWindow.Entry> find(String words) {
        return Collections.emptyList();
    }

    public void show(String id) {}

    public boolean wantsDepthTest() {
        return false;
    }

    public void mouseDragged(Minecraft minecraft, LostTalesUiHitBox box,
                             double x, double y, int button) {}

    public void mouseReleased(Minecraft minecraft, LostTalesUiHitBox box,
                              double x, double y, int button) {}

    public void focusChanged(boolean hasKeys) {}

    public boolean holdsKeys() {
        return false;
    }

    public void shown() {}

    public void hidden() {}
}
