package com.ninuna.losttales.client.window;

import com.ninuna.losttales.gui.style.LostTalesUiItemIcon;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

public final class OtherPage extends WindowPage {
    static final String ID_PREFIX = "page:";

    private final WindowPages.Page page;
    private final int instance;

    OtherPage(WindowPages.Page page, int instance) {
        this.page = page;
        this.instance = instance;
    }

    public WindowPages.Page page() {
        return this.page;
    }

    public PageContent content() {
        return this.page.content(this.instance);
    }

    @Override
    public String id() {
        return instanceId(ID_PREFIX + this.page.id, this.instance);
    }

    @Override
    public int instance() {
        return this.instance;
    }

    @Override
    public WindowPage withInstance(int instance) {
        return instance == this.instance ? this
                : instance == 1 || opensMoreThanOnce() ? this.page.tab(instance)
                : null;
    }

    @Override
    public void forgetCopy() {
        this.page.forgetCopy(this.instance);
    }

    @Override
    public boolean opensMoreThanOnce() {
        return this.page.opensMoreThanOnce();
    }

    @Override
    public String title() {
        String own = content().tabTitle();
        return own == null || own.length() == 0 ? this.page.title() : own;
    }

    @Override
    public int tone() {
        return content().tone();
    }

    @Override
    public void drawIcon(Minecraft minecraft, float x, float y, int alpha,
                         TabMark mark) {
        LostTalesUiItemIcon.drawFitted(minecraft, this.page.icon(), x, y,
                TabIcons.SIZE, alpha);
    }

    @Override
    public boolean isAvailable() {
        return content().isAvailable()
                && Views.closedWhy(Views.of(category())).length() == 0;
    }

    @Override
    public PageCategory category() {
        return this.page.category();
    }

    public boolean isShown() {
        Window window = WindowLayout.windowOf(this);
        return window != null && WindowScreen.current() != null
                && equals(WindowFrame.activeTab(window,
                        WindowFrame.visibleTabs(window)));
    }

    @Override
    public boolean isKeptInLayout() {
        return !this.page.opensByGame();
    }

    @Override
    public List<PageOption> options() {
        return content().options();
    }

    @Override
    public PageHelp help() {
        return new PageHelp(PageHelp.paragraphs(
                "gui.losttales.help.page." + this.page.id),
                content().keyAreas());
    }

    @Override
    public Settings.Place settingsPlace() {
        return content().settingsPlace();
    }

    @Override
    public boolean takeOption(String id) {
        return content().takeOption(id);
    }

    @Override
    public ToolStrip.Panel panel() {
        return content().panel();
    }

    @Override
    public boolean isPanelOut() {
        return content().isPanelOut();
    }

    @Override
    public void togglePanel() {
        content().togglePanel();
    }

    @Override
    public void resetPanels() {
        content().resetPanel();
    }

    @Override
    public String searchPrompt() {
        return content().searchPrompt();
    }

    @Override
    public int searchFound() {
        return content().found();
    }

    @Override
    public String searchUnavailable() {
        return content().searchPrompt().length() > 0 ? ""
                : StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.search.nothing", title());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OtherPage
                && ((OtherPage)other).page.id.equals(this.page.id)
                && ((OtherPage)other).instance == this.instance;
    }

    @Override
    public int hashCode() {
        return (this.page.id.hashCode() * 31 + 7) * 31 + this.instance;
    }
}
