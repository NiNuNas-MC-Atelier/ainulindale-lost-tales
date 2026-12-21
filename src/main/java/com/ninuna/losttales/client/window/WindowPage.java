package com.ninuna.losttales.client.window;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

public abstract class WindowPage {
    public interface Reader {
        WindowPage read(String id);
    }

    public static final String INSTANCE_MARK = "#";
    public static final int MAX_INSTANCE = 99;

    private static final List<Reader> READERS = new CopyOnWriteArrayList<Reader>();

    public static void addReader(Reader reader) {
        if (reader != null && !READERS.contains(reader)) {
            READERS.add(reader);
        }
    }

    public static WindowPage fromId(String id) {
        if (id == null) {
            return null;
        }
        int instance = instanceIn(id);
        for (Reader reader : READERS) {
            WindowPage tab = reader.read(pageIdIn(id));
            if (tab != null) {
                return instance == 1 ? tab : tab.withInstance(instance);
            }
        }
        return null;
    }

    public static int instanceIn(String id) {
        int mark = id == null ? -1 : id.lastIndexOf(INSTANCE_MARK);
        int number = mark > 0
                ? instanceNumber(id.substring(mark + INSTANCE_MARK.length())) : -1;
        return number > 1 ? number : 1;
    }

    public static String pageIdIn(String id) {
        return instanceIn(id) == 1 ? id
                : id.substring(0, id.lastIndexOf(INSTANCE_MARK));
    }

    private static int instanceNumber(String digits) {
        if (digits.length() == 0 || digits.length() > 2) {
            return -1;
        }
        for (int index = 0; index < digits.length(); index++) {
            if (!Character.isDigit(digits.charAt(index))) {
                return -1;
            }
        }
        int number = Integer.parseInt(digits);
        return number >= 1 && number <= MAX_INSTANCE ? number : -1;
    }

    protected static String instanceId(String pageId, int instance) {
        return instance <= 1 ? pageId : pageId + INSTANCE_MARK + instance;
    }

    public abstract String id();

    public int instance() {
        return 1;
    }

    public WindowPage withInstance(int instance) {
        return instance == 1 ? this : null;
    }

    public boolean opensMoreThanOnce() {
        return false;
    }

    public final WindowPage firstInstance() {
        WindowPage first = withInstance(1);
        return first == null ? this : first;
    }

    public void forgetCopy() {}

    public void duplicatedFrom(WindowPage source) {}

    public final boolean isCopyOf(WindowPage other) {
        return other != null && firstInstance().equals(other.firstInstance());
    }

    public abstract String title();

    public boolean answers(String filter) {
        return WindowMenus.matchesFilter(title(), filter);
    }

    public abstract int tone();

    public boolean hasIcon() {
        return true;
    }

    public abstract void drawIcon(Minecraft minecraft, float x, float y,
                                  int alpha, TabMark mark);

    public TabMark mark() {
        return TabMark.NONE;
    }

    public boolean hasDraft() {
        return false;
    }

    public boolean isMuted() {
        return false;
    }

    public boolean isReadOnly() {
        return false;
    }

    public boolean isKeptInLayout() {
        return true;
    }

    public boolean isAvailable() {
        return true;
    }

    public abstract PageCategory category();

    public List<PageOption> options() {
        return Collections.emptyList();
    }

    public Settings.Place settingsPlace() {
        return null;
    }

    public boolean takeOption(String id) {
        return false;
    }

    public PageHelp help() {
        return new PageHelp(null, null);
    }

    public ToolStrip.Panel panel() {
        return null;
    }

    public boolean isPanelOut() {
        return false;
    }

    public void togglePanel() {}

    public boolean hasMemberList() {
        return false;
    }

    public boolean isMemberListOut() {
        return false;
    }

    public void toggleMemberList() {}

    public void resetPanels() {}

    public String searchPrompt() {
        return "";
    }

    public String searchUnavailable() {
        return "";
    }

    public boolean walksSearch() {
        return false;
    }

    public int searchFound() {
        return 0;
    }

    public String searchCount() {
        return String.valueOf(Math.max(0, searchFound()));
    }

    public final String optionsTitle() {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.window.page.options", title());
    }

    @Override
    public String toString() {
        return id();
    }
}
