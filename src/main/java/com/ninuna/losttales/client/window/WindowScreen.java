package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.gui.LostTalesPointerOwner;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiRegionBlur;
import com.ninuna.losttales.client.input.LostTalesKeyPress;
import com.ninuna.losttales.client.keybinding.LostTalesKeyBindings;
import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiClip;
import com.ninuna.losttales.gui.style.LostTalesUiCutName;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public final class WindowScreen extends GuiChat
        implements LostTalesPointerOwner {
    private static final long DOUBLE_CLICK_NANOS = 500L * 1000000L;
    private static final long LOCK_NUDGE_NANOS = 600L * 1000000L;
    private static final int FIRST_TIP_GAP = 4;
    private static final int FIRST_TIP_LINE = 10;

    private static final List<ScreenPart.Maker> MAKERS =
            new CopyOnWriteArrayList<ScreenPart.Maker>();
    private static final String COMMAND_OPENER = "/";

    private static OtherPage pageToFocus;
    private static View viewNext;

    private final List<ScreenPart> parts = new ArrayList<ScreenPart>();
    private final PointerRegions regions = new PointerRegions();
    private final ToolStrip toolStrip = new ToolStrip();
    private final SnapAssist snapAssist = new SnapAssist();
    private final ViewsWindow views = new ViewsWindow();
    private final SnapLayoutsWindow snapLayouts = new SnapLayoutsWindow();
    private String snapRestingOn;
    private long snapRestingSince;
    private long snapAwaySince;
    private boolean snapRestPressed;
    private boolean showedWindows;
    private final WindowGestures gestures = new WindowGestures(
            new WindowGestures.Host() {
                @Override
                public TabRow.Row rowFor(Window window, WindowFrame frame,
                                         LostTalesGuiAnimationSample opening) {
                    return WindowScreen.this.rowFor(window, frame, opening);
                }

                @Override
                public LostTalesGuiAnimationSample opening() {
                    return WindowOpening.sample();
                }

                @Override
                public void selectWindow(Window window) {
                    WindowScreen.this.selectWindow(window);
                }

                @Override
                public void selectTab(WindowPage tab) {
                    WindowScreen.this.selectTab(tab);
                }

                @Override
                public void windowsMoved() {
                    for (ScreenPart part : WindowScreen.this.parts) {
                        part.windowsMoved();
                    }
                }

                @Override
                public void lockedMoveTried(Window window) {
                    nudgeLock(window);
                }
            }, this.snapAssist);
    private final StackFade stackFade = new StackFade();
    private final SubWindows subWindows = new SubWindows(this.stackFade);
    private final WindowBar bar = new WindowBar(new BarLead.Voice() {
        @Override
        public BarLead.Face faceFor(WindowPage tab) {
            for (ScreenPart part : WindowScreen.this.parts) {
                BarLead.Face face = part.identityFace(tab);
                if (face != null) {
                    return face;
                }
            }
            return null;
        }

        @Override
        public boolean menuOutFor(WindowPage tab) {
            for (ScreenPart part : WindowScreen.this.parts) {
                if (part.identityMenuOut(tab)) {
                    return true;
                }
            }
            return false;
        }
    });
    private final WindowMenus menus = new WindowMenus(this.subWindows);
    private final Settings settings = new Settings(this.menus);
    private final TabMenus tabMenus = new TabMenus(this, this.menus);
    private final ViewMenus viewMenus = new ViewMenus(this, this.menus);
    private final WindowNotice notice = new WindowNotice();
    private final BorderlessDent dent = new BorderlessDent();
    private WindowHover hover = WindowHover.NONE;
    private String hoverTip = "";
    private final TipTiming tipTiming = new TipTiming();
    private int hoverTipX;
    private int hoverTipY;
    private String stripPressWindowId;
    private long stripPressNanos;
    private int stripPressX;
    private int stripPressY;
    private int stripPressNumber;
    private SubWindow subStripPressWindow;
    private long subStripPressNanos;
    private double subStripPressX;
    private double subStripPressY;
    private int subStripPressNumber;
    private String edgePressWindowId;
    private long edgePressNanos;
    private int edgePressX;
    private int edgePressY;
    private int edgePressNumber;
    private String dividerPressWindowId;
    private long dividerPressNanos;
    private int dividerPressNumber;
    private double dividerPressX;
    private double dividerPressY;
    private int pressCount;
    private boolean openAnimationStarted;
    private String lockNudgeWindowId;
    private long lockNudgeNanos;
    private boolean subWindowsToRestore;
    private OtherPage focusedPage;
    private OtherPage pressedPage;
    private int pressedPageButton;
    private SubWindow pressedSubWindow;
    private final List<OtherPage> shownPages = new ArrayList<OtherPage>();
    private boolean depthTestAtStart;
    private final GuiScreen parent;
    private final boolean openedForChat;
    private final boolean openedForCommand;
    private final View openedForView;
    private WindowPage frontAfterOpening;

    public WindowScreen(String defaultText) {
        this(defaultText, null, pageToFocus == null && viewNext == null);
    }

    private WindowScreen(String defaultText, GuiScreen parent,
                         boolean openedForChat) {
        super(defaultText == null ? "" : defaultText);
        this.parent = parent;
        this.openedForChat = openedForChat;
        this.openedForCommand = this.openedForChat
                && COMMAND_OPENER.equals(defaultText);
        this.openedForView = viewNext;
        viewNext = null;
        for (ScreenPart.Maker maker : MAKERS) {
            ScreenPart part = maker.make(this);
            if (part != null) {
                this.parts.add(part);
            }
        }
    }

    public void closeScreen() {
        this.mc.displayGuiScreen(this.parent);
    }

    public boolean isOpenedForChat() {
        return this.openedForChat;
    }

    public boolean isOpenedForCommand() {
        return this.openedForCommand;
    }

    public static void addPart(ScreenPart.Maker maker) {
        if (maker != null && !MAKERS.contains(maker)) {
            MAKERS.add(maker);
        }
    }

    public static WindowScreen current() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft != null
                && minecraft.currentScreen instanceof WindowScreen
                ? (WindowScreen)minecraft.currentScreen : null;
    }

    static void forgetPending() {
        pageToFocus = null;
        viewNext = null;
    }

    public static void openPage(String pageId) {
        open(screenForPage(pageId, false));
    }

    private static boolean isClosed(View view) {
        return Views.closedWhy(view).length() > 0;
    }

    public static void openOver(OtherPage page) {
        View view = page == null ? null : Views.of(page.category());
        if (WindowLayout.openOver(page, view) == null) {
            return;
        }
        pageToFocus = page;
        WindowScreen current = current();
        if (current != null) {
            current.swapTo(view);
            return;
        }
        viewNext = view;
        open(new WindowScreen(""));
    }

    public static void openCustomView(int number) {
        View view = Views.numbered(number);
        if (view != null && isClosed(view)) {
            WindowScreen current = current();
            if (current != null) {
                current.sayClosed(view);
            }
            return;
        }
        if (view == null) {
            view = Views.make(number);
            if (view == null) {
                return;
            }
            WindowLayout.persist();
        }
        WindowScreen current = current();
        if (current != null) {
            current.viewsChanged();
            current.viewKey(view);
            return;
        }
        viewNext = view;
        open(new WindowScreen(""));
    }

    private void viewKey(View view) {
        if (WindowView.isOn(view)) {
            closeScreen();
            return;
        }
        swapTo(view);
    }

    public static void openView(String pageId) {
        open(screenForPage(pageId, true));
    }

    private static void open(GuiScreen screen) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (screen != null && minecraft != null
                && minecraft.currentScreen != screen) {
            minecraft.displayGuiScreen(screen);
        }
    }

    public static GuiScreen screenForPage(String pageId) {
        return screenForPage(pageId, false);
    }

    private static GuiScreen screenForPage(String pageId, boolean byKey) {
        Minecraft minecraft = Minecraft.getMinecraft();
        OtherPage page = WindowPages.tab(pageId);
        if (page != null && isClosed(Views.of(page.category()))) {
            return null;
        }
        boolean onScreen = minecraft != null
                && minecraft.currentScreen instanceof WindowScreen;
        Window holding = minecraft == null || page == null ? null
                : byKey || !onScreen ? WindowLayout.showView(page)
                : WindowLayout.showPage(page);
        if (holding == null) {
            return null;
        }
        WindowPage shown = holding.getActiveTab();
        pageToFocus = shown instanceof OtherPage ? (OtherPage)shown : page;
        if (minecraft.currentScreen instanceof WindowScreen) {
            WindowView.show(pageToFocus);
            return minecraft.currentScreen;
        }
        return new WindowScreen("");
    }

    public <T extends ScreenPart> T part(Class<T> kind) {
        for (ScreenPart part : this.parts) {
            if (kind.isInstance(part)) {
                return kind.cast(part);
            }
        }
        return null;
    }

    public GuiTextField inputField() {
        return this.inputField;
    }

    public void setInputField(GuiTextField field) {
        this.inputField = field;
    }

    public FontRenderer font() {
        return this.fontRendererObj;
    }

    public PointerRegions regions() {
        return this.regions;
    }

    public SubWindows subWindows() {
        return this.subWindows;
    }

    public WindowMenus menus() {
        return this.menus;
    }

    public Settings settings() {
        return this.settings;
    }

    List<ScreenPart> parts() {
        return Collections.unmodifiableList(this.parts);
    }

    public WindowGestures gestures() {
        return this.gestures;
    }

    public WindowHover hover() {
        return this.hover;
    }

    public OtherPage focusedPage() {
        return this.focusedPage;
    }

    public void vanillaKeyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            closeScreen();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    public void drawItemTooltip(ItemStack stack, int x, int y) {
        renderToolTip(stack, x, y);
    }

    public void insertIntoInput(String token) {
        for (ScreenPart part : this.parts) {
            if (part.insertText(token)) {
                return;
            }
        }
    }

    public void focusPage(OtherPage page) {
        if (page == null || page.equals(this.focusedPage)) {
            return;
        }
        leavePage();
        if (this.toolStrip.isFocused()) {
            releaseSearch();
        }
        this.subWindows.blur();
        this.focusedPage = page;
        page.content().focusChanged(true);
        syncTypingFocus();
    }

    public void leavePage() {
        OtherPage left = this.focusedPage;
        this.focusedPage = null;
        if (left != null) {
            left.content().focusChanged(false);
        }
    }

    private void syncPageFocus() {
        if (pageToFocus != null) {
            OtherPage page = pageToFocus;
            pageToFocus = null;
            focusPage(page);
        }
        if (this.focusedPage != null) {
            Window window = WindowLayout.windowOf(this.focusedPage);
            if (window == null
                    || !this.focusedPage.equals(window.getActiveTab())) {
                leavePage();
                syncTypingFocus();
            }
        }
    }

    public void syncTypingFocus() {
        SubWindow front = this.subWindows.focused();
        if (this.toolStrip.isFocused() && front != null) {
            front.content.releaseKeys();
        }
        boolean elsewhere = this.toolStrip.isFocused()
                || front != null && front.content.holdsKeys()
                || this.focusedPage != null || !hasField();
        if (this.inputField.isFocused() == elsewhere) {
            this.inputField.setFocused(!elsewhere);
        }
    }

    private boolean hasField() {
        for (ScreenPart part : this.parts) {
            if (part.hasField()) {
                return true;
            }
        }
        return false;
    }

    public static boolean fieldKeeps(LostTalesKeyPress press) {
        return !press.command || press.is(Keyboard.KEY_BACK)
                || press.is(Keyboard.KEY_DELETE)
                || press.is(Keyboard.KEY_LEFT) || press.is(Keyboard.KEY_RIGHT)
                || press.is(Keyboard.KEY_C) || press.is(Keyboard.KEY_V)
                || press.is(Keyboard.KEY_X)
                || press.is(Keyboard.KEY_A) && !press.shift;
    }

    public String typedWindowId() {
        for (ScreenPart part : this.parts) {
            String id = part.typedWindowId();
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    private Window keysWindow() {
        if (this.focusedPage != null) {
            return WindowLayout.windowOf(this.focusedPage);
        }
        for (ScreenPart part : this.parts) {
            Window window = part.keyWindow();
            if (window != null) {
                return window;
            }
        }
        return null;
    }

    public static boolean isEmpty() {
        for (Window window : WindowLayout.windows()) {
            for (WindowPage tab : window.getTabs()) {
                if (WindowView.isShown(tab)) {
                    return false;
                }
            }
        }
        return true;
    }

    public void selectWindow(Window window) {
        for (ScreenPart part : this.parts) {
            if (part.selectWindow(window)) {
                return;
            }
        }
        if (window != null) {
            WindowLayout.raise(window.getId());
        }
    }

    public void selectTab(WindowPage tab) {
        for (ScreenPart part : this.parts) {
            if (part.selectTab(tab)) {
                return;
            }
        }
        if (WindowLayout.holds(tab)) {
            WindowLayout.setActiveTab(tab);
            Window window = WindowLayout.windowOf(tab);
            if (window != null) {
                WindowLayout.raise(window.getId());
            }
        } else if (tab instanceof OtherPage) {
            WindowLayout.showPage((OtherPage)tab);
        }
    }

    public void closeTab(WindowPage tab) {
        Window window = WindowLayout.windowOf(tab);
        if (heldByLock(window)) {
            return;
        }
        boolean hadKeys = tab != null && window != null
                && window == keysWindow() && tab.equals(window.getActiveTab());
        closeOnly(tab);
        WindowPage front = hadKeys && WindowLayout.windows().contains(window)
                ? window.getActiveTab() : null;
        if (front != null && !front.equals(tab)) {
            jumpToTab(front);
        }
    }

    private void closeMarkedOr(WindowPage page) {
        if (!TabSelection.isGroup()) {
            closeTab(page);
            return;
        }
        Window window = WindowLayout.window(TabSelection.windowId());
        if (heldByLock(window)) {
            return;
        }
        List<WindowPage> marked = TabSelection.selectedIn(window);
        for (int index = 0; index < marked.size(); index++) {
            closeOnly(marked.get(index));
        }
        TabSelection.clear();
    }

    private void closeOnly(WindowPage tab) {
        for (ScreenPart part : this.parts) {
            if (part.closeTab(tab)) {
                return;
            }
        }
        if (WindowLayout.close(tab)) {
            TabSelection.clear();
        }
    }

    public void closeWindow(Window window) {
        if (heldByLock(window)) {
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.closeWindow(window)) {
                return;
            }
        }
        if (window != null && WindowLayout.closeWindow(window.getId())) {
            TabSelection.prune();
        }
    }

    @Override
    public void initGui() {
        if (!this.openAnimationStarted) {
            if (this.openedForView != null) {
                WindowView.forView(this.openedForView);
            } else if (this.openedForCommand) {
                WindowView.forConsole();
            } else if (this.openedForChat || pageToFocus == null) {
                WindowView.forChat();
            } else {
                WindowView.forPage(pageToFocus);
            }
            WindowLayout.buildView(WindowView.current());
            if (this.openedForView != null) {
                this.frontAfterOpening = viewFront(this.openedForView);
            }
            for (ScreenPart part : this.parts) {
                part.opening(pageToFocus);
            }
        }
        for (ScreenPart part : this.parts) {
            part.beforeInit();
        }
        super.initGui();
        this.toolStrip.bind(makeField());
        this.gestures.bind(this.mc, this.fontRendererObj, this.width,
                this.height);
        this.subWindows.bind(this.width, this.height);
        this.snapLayouts.bind(this.width, this.height);
        for (ScreenPart part : this.parts) {
            part.init();
        }
        if (!this.openAnimationStarted) {
            this.openAnimationStarted = true;
            if (this.frontAfterOpening != null) {
                jumpToTab(this.frontAfterOpening);
                this.frontAfterOpening = null;
            }
            WindowOpening.start();
            if (this.openedForChat && !this.openedForCommand) {
                FirstTips.chatOpened();
            }
            for (ScreenPart part : this.parts) {
                part.opened();
            }
            this.subWindowsToRestore = true;
        }
    }

    public GuiTextField makeField() {
        return WindowFields.make(ToolStrip.FIELD_HEIGHT, 0, false);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        for (Window window : new ArrayList<Window>(WindowLayout.windows())) {
            List<WindowPage> shown = WindowFrame.visibleTabs(window);
            WindowPage front = WindowFrame.activeTab(window, shown);
            PageContent content = shown.isEmpty() ? null
                    : WindowPages.contentOf(front);
            if (content != null) {
                content.tick();
            }
            WindowSplit split = shown.isEmpty() ? null : window.splitOf(front);
            WindowPage other = split == null ? null : split.other(front);
            PageContent beside = other == null || !shown.contains(other) ? null
                    : WindowPages.contentOf(other);
            if (content != null && beside != null) {
                beside.tick();
            }
        }
        for (ScreenPart part : this.parts) {
            part.tick();
        }
        boolean showing = !isEmpty();
        if (this.showedWindows && !showing) {
            closeScreen();
            return;
        }
        this.showedWindows = showing;
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        // This instance is gone and nothing else would release the drag.
        this.gestures.cancelDrags();
        this.subWindows.cancel();
        SubWindowPlaces.rememberOpen(this.subWindows.openWindows());
        WindowSearch.release();
        Borderless.leaveAll();
        FirstTips.screenClosed();
        LostTalesUiCutName.forgetAll();
        leavePage();
        this.pressedPage = null;
        this.pressedSubWindow = null;
        for (OtherPage page : this.shownPages) {
            page.content().hidden();
        }
        this.shownPages.clear();
        WindowView.clear();
        for (ScreenPart part : this.parts) {
            part.closed();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        LostTalesKeyPress press = LostTalesKeyPress.read(typedChar, keyCode);
        syncTypingFocus();
        if (this.menus.capture(this.subWindows.focused(), press)) {
            syncTypingFocus();
            return;
        }
        if (handleSnapKey(press)) {
            return;
        }
        if (viewKeyPressed(press)) {
            return;
        }
        if (borderlessKey(press)) {
            return;
        }
        if (tabKey(press)) {
            return;
        }
        if (press.is(Keyboard.KEY_F1) && !press.command && !press.alt) {
            Window window = isEmpty() ? null : keysWindow();
            this.tabMenus.toggleHelp(window == null ? null
                    : window.getActiveTab(), null);
            syncTypingFocus();
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.keyOverAll(press)) {
                return;
            }
        }
        if (this.focusedPage != null && fieldKeeps(press)) {
            PageContent content = WindowPages.contentOf(this.focusedPage);
            if (keyCode == Keyboard.KEY_ESCAPE
                    && this.subWindows.focused() == null
                    && (content == null || !content.holdsKeys())
                    && Borderless.leave(WindowLayout.windowOf(
                            this.focusedPage))) {
                return;
            }
            if (content != null && (content.holdsKeys() || !press.command)
                    && content.keyTyped(typedChar, keyCode)) {
                return;
            }
            if (keyCode == Keyboard.KEY_TAB && !press.command && !press.alt
                    && (content == null || !content.holdsKeys())) {
                walkTabs(WindowLayout.windowOf(this.focusedPage),
                        press.shift ? -1 : 1);
                return;
            }
            if (keyCode != Keyboard.KEY_ESCAPE) {
                return;
            }
        }
        for (ScreenPart part : this.parts) {
            part.keyPassing(press);
        }
        SubWindow pointerLayouts = snapLayoutsOut();
        if (keyCode == Keyboard.KEY_ESCAPE && pointerLayouts != null
                && this.snapLayouts.goesWithPointer()) {
            this.subWindows.close(pointerLayouts);
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE && this.snapAssist.isOpen()) {
            this.snapAssist.close();
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE
                && (this.gestures.isDragging()
                        || this.subWindows.isHolding())) {
            this.gestures.cancelDrags();
            this.subWindows.cancel();
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.keyForTypedWindow(press)) {
                return;
            }
        }
        if (press.isCommand(Keyboard.KEY_F)) {
            openSearch();
            return;
        }
        if (this.toolStrip.isFocused() && fieldKeeps(press)) {
            handleSearchKey(typedChar, keyCode);
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            SubWindow inFront = this.subWindows.focused();
            if (inFront != null && inFront.content.dismissPopup()) {
                return;
            }
            if (this.subWindows.closeFocused()) {
                syncTypingFocus();
                return;
            }
            if (Borderless.leave(keysWindow())) {
                return;
            }
        }
        if (menuShortcut(press)) {
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.keyShortcut(press)) {
                return;
            }
        }
        SubWindow front = this.subWindows.focused();
        if (front != null && front.content.holdsKeys() && fieldKeeps(press)) {
            typeIntoSubWindow(front, press);
            return;
        }
        if (!hasField()) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                closeScreen();
            } else if (press.isCommand(Keyboard.KEY_W)
                    && this.focusedPage != null) {
                closeMarkedOr(this.focusedPage);
            }
            return;
        }
        if (this.focusedPage == null && (press.types
                || keyCode == Keyboard.KEY_BACK
                || keyCode == Keyboard.KEY_DELETE)) {
            Window typedIn = keysWindow();
            if (typedIn != null) {
                WindowLayout.raise(typedIn.getId());
            }
            Borderless.leave(typedIn);
        }
        for (ScreenPart part : this.parts) {
            if (part.keyTyped(press)) {
                return;
            }
        }
    }

    private boolean borderlessKey(LostTalesKeyPress press) {
        if (!press.alt || press.key != Keyboard.KEY_RETURN
                && press.key != Keyboard.KEY_NUMPADENTER) {
            return false;
        }
        toggleBorderless(isEmpty() ? null : keysWindow());
        return true;
    }

    void toggleBorderless(Window window) {
        if (window == null) {
            return;
        }
        if (Borderless.leave(window) || !Borderless.enter(window)) {
            return;
        }
        if (WindowSearch.isOpenOn(window.getId())) {
            releaseSearch();
        }
        jumpToTab(window.getActiveTab());
    }

    private boolean tabKey(LostTalesKeyPress press) {
        if (!press.command || press.alt) {
            return false;
        }
        SubWindow front = this.subWindows.focused();
        boolean subWindowKeys = front != null && front.content.holdsKeys();
        PageContent page = WindowPages.contentOf(this.focusedPage);
        boolean fieldHasWords = subWindowKeys || this.toolStrip.isFocused()
                || page != null && page.holdsKeys();
        int key = press.key;
        WindowPage from = keysTab();
        Window window = keysWindow();
        List<WindowPage> row = window == null
                ? Collections.<WindowPage>emptyList()
                : WindowFrame.visibleTabs(window);
        WindowPage next;
        if (key == Keyboard.KEY_TAB) {
            if (subWindowKeys
                    && front.content.keyTyped(press.character, key)) {
                syncTypingFocus();
                return true;
            }
            next = TabWalk.step(TabWalk.everyTab(WindowLayout.windows()),
                    from, press.shift ? -1 : 1);
        } else if (key == Keyboard.KEY_NEXT || key == Keyboard.KEY_PRIOR) {
            next = TabWalk.step(row, from, key == Keyboard.KEY_NEXT ? 1 : -1);
        } else if ((key == Keyboard.KEY_RIGHT || key == Keyboard.KEY_LEFT)
                && !fieldHasWords) {
            next = TabWalk.step(row, from, key == Keyboard.KEY_RIGHT ? 1 : -1);
        } else if (key >= Keyboard.KEY_1 && key <= Keyboard.KEY_9) {
            next = TabWalk.ordinal(row, key - Keyboard.KEY_1 + 1);
        } else {
            return false;
        }
        if (next != null && !next.equals(from)) {
            TabSelection.clear();
            jumpToTab(next);
        }
        return true;
    }

    public void walkTabs(Window window, int step) {
        if (window == null) {
            return;
        }
        List<WindowPage> row = WindowFrame.visibleTabs(window);
        WindowPage from = WindowFrame.activeTab(window, row);
        WindowPage next = TabWalk.step(row, from, step);
        if (next != null && !next.equals(from)) {
            TabSelection.clear();
            jumpToTab(next);
        }
    }

    private WindowPage keysTab() {
        if (this.focusedPage != null) {
            return this.focusedPage;
        }
        Window window = keysWindow();
        return window == null ? null : WindowFrame.activeTab(window,
                WindowFrame.visibleTabs(window));
    }

    private boolean viewKeyPressed(LostTalesKeyPress press) {
        int key = press.key;
        int custom = key <= 0 ? 0 : Views.numberForKey(key);
        OtherPage page = key <= 0 || custom > 0 ? null
                : WindowPages.tabForKey(key);
        View channels = Views.of(PageCategory.CHANNELS);
        View consoles = Views.of(PageCategory.CONSOLES);
        boolean chat = key > 0 && custom == 0 && page == null
                && channels != null && key == channels.key();
        boolean command = key > 0 && custom == 0 && page == null && !chat
                && consoles != null && key == consoles.key();
        View view = custom > 0 ? Views.numbered(custom)
                : page != null ? Views.of(page.category())
                : chat ? channels : command ? consoles : null;
        ViewKeys.Act act = ViewKeys.act(custom > 0 || view != null,
                press.command || press.alt, fieldTypedIn(), press.types,
                pageAnswersKey(key), view != null && WindowView.isOn(view));
        if (act == ViewKeys.Act.PASS) {
            return false;
        }
        if (act == ViewKeys.Act.CLOSE) {
            closeScreen();
            return true;
        }
        if (custom > 0) {
            openCustomView(custom);
            return true;
        }
        if (page != null) {
            return turnTo(page);
        }
        chatKey(view, command);
        return true;
    }

    private boolean fieldTypedIn() {
        SubWindow front = this.subWindows.focused();
        if (this.toolStrip.isFocused()
                || front != null && front.content.holdsKeys()) {
            return true;
        }
        if (front != null && front.kind == ViewsWindow.KIND) {
            return false;
        }
        if (this.focusedPage != null) {
            PageContent content = WindowPages.contentOf(this.focusedPage);
            return content != null && content.holdsKeys();
        }
        return hasField();
    }

    private boolean pageAnswersKey(int key) {
        PageContent content = WindowPages.contentOf(this.focusedPage);
        return content != null && !content.holdsKeys()
                && PageKeys.answersKey(content.keyAreas(), key);
    }

    private void chatKey(View view, boolean command) {
        if (isClosed(view)) {
            sayClosed(view);
            return;
        }
        if (this.toolStrip.isFocused()) {
            releaseSearch();
        }
        WindowView.forView(view);
        WindowLayout.buildView(view);
        this.showedWindows = !isEmpty();
        leavePage();
        for (ScreenPart part : this.parts) {
            if (part.chatKey(command)) {
                syncTypingFocus();
                return;
            }
        }
        WindowPage front = viewFront(view);
        if (front != null) {
            jumpToTab(front);
        }
        syncTypingFocus();
    }

    public boolean turnTo(OtherPage page) {
        if (page != null && isClosed(Views.of(page.category()))) {
            sayClosed(Views.of(page.category()));
            return true;
        }
        if (page == null || !page.isAvailable()) {
            return false;
        }
        if (WindowView.isFor(page)) {
            closeScreen();
            return true;
        }
        WindowView.forPage(page);
        Window holding = WindowLayout.showView(page);
        this.showedWindows = !isEmpty();
        if (holding == null) {
            return false;
        }
        WindowPage shown = holding.getActiveTab();
        focusPage(shown instanceof OtherPage ? (OtherPage)shown : page);
        syncTypingFocus();
        return true;
    }

    void swapTo(View view) {
        if (view == null) {
            return;
        }
        if (isClosed(view)) {
            sayClosed(view);
            return;
        }
        WindowView.forView(view);
        WindowLayout.buildView(view);
        this.showedWindows = !isEmpty();
        WindowPage front = viewFront(view);
        if (front != null) {
            jumpToTab(front);
        } else {
            leavePage();
        }
        syncTypingFocus();
    }

    private void sayClosed(View view) {
        Window window = isEmpty() ? null : keysWindow();
        showNotice(window == null ? null : window.getId(),
                Views.closedWhy(view));
    }

    private static WindowPage viewFront(View view) {
        List<Window> stacked = WindowLayout.stacked();
        for (int index = stacked.size() - 1; index >= 0; index--) {
            Window window = stacked.get(index);
            if (WindowLayout.viewOf(window) != view) {
                continue;
            }
            WindowPage front = WindowFrame.activeTab(window,
                    WindowFrame.visibleTabs(window));
            if (front != null) {
                return front;
            }
        }
        return null;
    }

    void openNewPageWindow() {
        OtherPage newPage = WindowPages.tab(NewPage.PAGE_ID);
        WindowPage copy = newPage == null ? null
                : WindowLayout.openCopy(newPage, null);
        if (copy != null) {
            jumpToTab(copy);
        }
    }

    void toggleViews(SubWindowAnchor anchor) {
        this.subWindows.toggle(ViewsWindow.KIND, "", this.views, null,
                this.views.firstContentBox(anchor,
                        this.subWindows.screenRoom()));
    }

    private boolean viewsOut() {
        SubWindow out = this.subWindows.find(ViewsWindow.KIND, "");
        return out != null && out.isOpen();
    }

    private boolean menuShortcut(LostTalesKeyPress press) {
        boolean search = press.isCommand(Keyboard.KEY_A) && press.shift;
        boolean open = press.isCommand(Keyboard.KEY_N);
        boolean switcher = press.isCommand(Keyboard.KEY_K);
        boolean settings = press.command
                && LostTalesKeyBindings.isSettingsKey(press.key);
        if (!search && !open && !switcher && !settings) {
            return false;
        }
        leaveSearchForMenu();
        Window window = isEmpty() ? null : keysWindow();
        if (search) {
            this.tabMenus.toggleSearch(window, null);
        } else if (open) {
            openNewPage(window);
        } else if (switcher) {
            this.tabMenus.toggleSwitcher(window);
        } else {
            turnTo(WindowPages.tab(ClientSettingsPage.PAGE_ID));
        }
        syncTypingFocus();
        return true;
    }

    private void typeIntoSubWindow(SubWindow front, LostTalesKeyPress press) {
        for (ScreenPart part : this.parts) {
            if (part.keyIntoSubWindow(front, press)) {
                syncTypingFocus();
                return;
            }
        }
        front.content.keyTyped(press.character, press.key);
    }

    private void openSearch() {
        Window typed = keysWindow();
        WindowPage inFront = typed == null ? null
                : WindowSearch.frontOf(typed.getId());
        if (inFront == null || inFront.searchUnavailable().length() > 0) {
            return;
        }
        leavePage();
        SubWindow front = this.subWindows.focused();
        if (front != null) {
            front.content.releaseKeys();
        }
        WindowSearch.open(typed.getId(), inFront);
        this.toolStrip.setText(WindowSearch.query());
        focusSearch(true);
    }

    private void closeSearch() {
        String windowId = WindowSearch.windowId();
        WindowPage copy = WindowSearch.frontOf(windowId);
        if (WindowSearch.typesFor(copy)) {
            WindowSearch.clear(copy.id());
        }
        releaseSearch();
    }

    private void clearSearchIn(Window window) {
        if (WindowSearch.isOpenOn(window.getId())) {
            closeSearch();
            return;
        }
        WindowPage copy = WindowSearch.frontOf(window.getId());
        if (copy != null) {
            WindowSearch.clear(copy.id());
        }
    }

    private void releaseSearch() {
        WindowSearch.release();
        this.toolStrip.setText("");
        focusSearch(false);
    }

    private void focusSearch(boolean on) {
        this.toolStrip.focus(on);
        syncTypingFocus();
    }

    public void leaveSearchForMenu() {
        if (this.toolStrip.isFocused()) {
            releaseSearch();
        }
    }

    private static OtherPage searchedPage() {
        WindowPage front = WindowSearch.frontOf(WindowSearch.windowId());
        return front instanceof OtherPage ? (OtherPage)front : null;
    }

    private void handleSearchKey(char typedChar, int keyCode) {
        OtherPage page = searchedPage();
        boolean enter = keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER;
        if (keyCode == Keyboard.KEY_ESCAPE) {
            closeSearch();
            focusPage(page);
            return;
        }
        if (page != null) {
            PageContent content = WindowPages.contentOf(page);
            boolean taken = content != null && content.searchKey(keyCode);
            if (enter) {
                focusSearch(false);
                focusPage(page);
                return;
            }
            if (taken) {
                return;
            }
        } else if (enter) {
            walkSearch(WindowLayout.window(WindowSearch.windowId()),
                    !isShiftKeyDown());
            return;
        }
        if (this.toolStrip.keyTyped(typedChar, keyCode)) {
            WindowSearch.setQuery(this.toolStrip.text());
        }
    }

    private void walkSearch(Window window, boolean forward) {
        if (window == null) {
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.walkSearch(window, forward)) {
                return;
            }
        }
    }

    void searchIn(Window window) {
        selectWindow(window);
        leavePage();
        WindowPage front = WindowSearch.frontOf(window.getId());
        if (!WindowSearch.isOpenOn(window.getId())
                || !WindowSearch.typesFor(front)) {
            WindowSearch.open(window.getId(), front);
            this.toolStrip.setText(WindowSearch.query());
        }
        focusSearch(true);
    }

    private void rightClickToolStrip(WindowHover press, double x) {
        selectWindow(press.window);
        this.tabMenus.showTabMenu(press.window.getActiveTab(),
                SubWindowAnchor.onToolStrip(press.frame, press.row,
                        (int)Math.floor(x), this.width, this.height), false);
    }

    private void takeStripOption(WindowHover press, double x) {
        WindowPage front = press.window == null ? null
                : press.window.getActiveTab();
        PageOption option = press.stripOption;
        if (front == null || option == null || !option.isAvailable()) {
            return;
        }
        if (TabMenus.opensSomething(option)) {
            this.tabMenus.toggleOption(front, option, WindowMenus.hangingFrom(
                    SubWindowAnchor.onToolStrip(press.frame, press.row,
                            (int)Math.floor(x), this.width, this.height)));
            return;
        }
        front.takeOption(option.id);
    }

    private void clickToolStrip(WindowHover press, double x, double y,
                                int button) {
        if (button == 1 && press.frame != null && press.window != null
                && press.row != null) {
            rightClickToolStrip(press, x);
            return;
        }
        if (button != 0 || press.frame == null || press.window == null
                || press.stripPart == null || press.row == null
                || ToolStrip.greyedWhy(press.stripPart, press.window)
                        .length() > 0) {
            return;
        }
        if (ToolStrip.heldByPadlock(press.stripPart, press.window)) {
            heldByLock(press.window);
            return;
        }
        WindowPage front = press.row.selected;
        switch (press.stripPart) {
            case PANEL:
                if (front != null) {
                    front.togglePanel();
                }
                return;
            case OPTION:
                takeStripOption(press, x);
                return;
            case OVERFLOW:
                this.tabMenus.toggleOverflow(press.window.getActiveTab(),
                        SubWindowAnchor.onToolStrip(press.frame, press.row,
                                (int)Math.floor(x), this.width, this.height));
                return;
            case SETTINGS:
                this.tabMenus.toggleSettings(press.window.getActiveTab(),
                        SubWindowAnchor.onToolStrip(press.frame, press.row,
                                (int)Math.floor(x), this.width, this.height));
                return;
            case SPLIT:
                this.tabMenus.toggleSplit(press.window.getActiveTab(),
                        WindowMenus.hangingFrom(SubWindowAnchor.onToolStrip(
                                press.frame, press.row, (int)Math.floor(x),
                                this.width, this.height)));
                return;
            case DUPLICATE:
                duplicate(press.window.getActiveTab());
                return;
            case HELP:
                this.tabMenus.toggleHelp(press.window.getActiveTab(),
                        SubWindowAnchor.onToolStrip(press.frame, press.row,
                                (int)Math.floor(x), this.width, this.height));
                syncTypingFocus();
                return;
            case MEMBERS_TOGGLE:
                if (front != null) {
                    front.toggleMemberList();
                }
                return;
            case BORDERLESS:
                toggleBorderless(press.window);
                return;
            case FIELD:
                searchIn(press.window);
                this.toolStrip.clickField(press.row, x, y);
                return;
            case ICON:
                if (WindowSearch.wordsIn(press.window.getId()).length() > 0) {
                    clearSearchIn(press.window);
                } else {
                    searchIn(press.window);
                }
                return;
            case PREVIOUS:
                walkSearch(press.window, false);
                return;
            case NEXT:
                walkSearch(press.window, true);
                return;
            default:
                return;
        }
    }

    void openNewPage(Window window) {
        OtherPage newPage = WindowPages.tab(NewPage.PAGE_ID);
        if (newPage == null) {
            return;
        }
        WindowPage copy = window == null ? null
                : WindowLayout.openCopyIn(newPage, window.getId());
        if (copy == null) {
            openNewPageWindow();
            return;
        }
        jumpToTab(copy);
    }

    void duplicate(WindowPage tab) {
        WindowPage copy = WindowLayout.duplicate(tab);
        if (copy != null) {
            jumpToTab(copy);
        }
    }

    public void openFromNewPage(OtherPage newPage, WindowPage picked) {
        if (picked == null) {
            return;
        }
        WindowPage copy = WindowLayout.replaceTab(newPage, picked);
        if (copy != null) {
            jumpToTab(copy);
            return;
        }
        Window holding = newPage == null ? null
                : WindowLayout.windowOf(newPage);
        WindowPage shown = holding == null ? null
                : WindowLayout.openCopyIn(picked, holding.getId());
        if (shown == null) {
            shown = WindowLayout.openByHand(picked, null);
        }
        if (shown != null) {
            jumpToTab(shown);
        }
    }

    public void showOnPage(String pageId, String reference, String windowId) {
        OtherPage tab = WindowPages.tab(pageId);
        WindowPage shown = tab == null ? null
                : WindowLayout.openByHand(tab, windowId);
        if (!(shown instanceof OtherPage)) {
            return;
        }
        jumpToTab(shown);
        if (reference != null) {
            ((OtherPage)shown).content().show(reference);
        }
    }

    public void jumpToTab(WindowPage tab) {
        Window window = tab == null ? null : WindowLayout.windowOf(tab);
        if (window == null) {
            return;
        }
        WindowView.show(tab);
        WindowLayout.raise(window.getId());
        selectTab(tab);
        if (tab instanceof OtherPage) {
            focusPage((OtherPage)tab);
        } else {
            leavePage();
        }
        syncTypingFocus();
    }

    private void pressDent(Window window, BorderlessDent.Part part) {
        if (part == BorderlessDent.Part.EXIT) {
            Borderless.leave(window);
        }
    }

    private static String dentTip(WindowHover hover) {
        return hover.window == null
                || hover.dentPart != BorderlessDent.Part.EXIT ? ""
                : StatCollector.translateToLocal(
                        "gui.losttales.window.borderless.leave");
    }

    void makeView() {
        View made = Views.make();
        if (made == null) {
            sayWhyGreyedHere(StatCollector.translateToLocalFormatted(
                    "gui.losttales.window.views.full",
                    Integer.valueOf(Views.MAX_CUSTOM)));
            return;
        }
        viewsChanged();
        swapTo(made);
    }

    void showViewMenu(View view, SubWindowAnchor anchor) {
        this.viewMenus.show(view, anchor);
    }

    void viewsChanged() {
        this.subWindows.refit(this.subWindows.find(ViewsWindow.KIND, ""));
        WindowLayout.persist();
    }

    void askResetView(final View view) {
        askOnScreen("view_reset:" + view.id(),
                StatCollector.translateToLocal("gui.losttales.window.views.reset"),
                StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.views.reset.detail", view.title()),
                StatCollector.translateToLocal(
                        "gui.losttales.window.views.reset.confirm"),
                new Runnable() {
                    @Override
                    public void run() {
                        WindowLayout.resetView(view);
                        if (WindowView.isOn(view)) {
                            swapTo(view);
                        }
                    }
                });
    }

    void askDeleteView(final View view) {
        askOnScreen("view_delete:" + view.id(),
                StatCollector.translateToLocal("gui.losttales.window.views.delete"),
                StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.views.delete.detail", view.title()),
                StatCollector.translateToLocal(
                        "gui.losttales.window.views.delete.confirm"),
                new Runnable() {
                    @Override
                    public void run() {
                        boolean shown = WindowView.isOn(view);
                        if (!Views.delete(view)) {
                            return;
                        }
                        WindowLayout.forgetView(view);
                        viewsChanged();
                        if (shown) {
                            swapTo(WindowView.shownBefore(view));
                        }
                    }
                });
    }

    public void askOnScreen(String key, String title, String detail,
                            String confirmLabel, Runnable action) {
        SubWindow asking = this.subWindows.find(SubWindowKind.QUESTION, key);
        QuestionWindow question = asking != null
                && asking.content instanceof QuestionWindow
                ? (QuestionWindow)asking.content : new QuestionWindow();
        question.ask(title, detail, confirmLabel, action);
        LostTalesUiHitBox room = this.subWindows.screenRoom();
        int width = question.naturalWidth();
        int height = question.naturalHeight(width);
        this.subWindows.open(SubWindowKind.QUESTION, key, question, null,
                new LostTalesUiHitBox(
                        Math.floor(room.left + (room.width - width) / 2.0D),
                        Math.floor(room.top + (room.height - height) / 2.0D),
                        width, height));
    }

    private boolean handleSnapKey(LostTalesKeyPress press) {
        int keyCode = press.key;
        SubWindow layouts = snapLayoutsOut();
        if (layouts != null && this.snapLayouts.isByKeys()
                && !press.alt && !press.command) {
            SnapKeys.Direction walk = SnapKeys.direction(keyCode);
            if (walk != null) {
                this.snapLayouts.step(walk);
                return true;
            }
            if (keyCode == Keyboard.KEY_RETURN
                    || keyCode == Keyboard.KEY_NUMPADENTER) {
                this.snapLayouts.takeKeyZone();
                return true;
            }
        }
        if (!press.alt || this.gestures.isDragging()) {
            return false;
        }
        Window window = keysWindow();
        boolean snapKey = keyCode == Keyboard.KEY_Z
                || SnapKeys.direction(keyCode) != null;
        if (window == null || !snapKey) {
            return false;
        }
        if (heldByLock(window)) {
            return true;
        }
        if (Borderless.leave(window)) {
            return true;
        }
        if (keyCode == Keyboard.KEY_Z) {
            if (layouts != null && this.snapLayouts.isByKeys()
                    && window.getId().equals(this.snapLayouts.windowId())) {
                this.subWindows.close(layouts);
                return true;
            }
            openSnapLayouts(window, null, false, true);
            return true;
        }
        SnapKeys.Direction direction = SnapKeys.direction(keyCode);
        Window.ScreenFill next = SnapKeys.next(window.getFill(), direction);
        sendWindowTo(window, next, SnapLayouts.layoutFor(next),
                Collections.<String, Window.ScreenFill>emptyMap());
        return true;
    }

    void snapFromLayouts(Window window, Window.ScreenFill fill,
                         Window.ScreenFill[] layout,
                         Map<String, Window.ScreenFill> companions) {
        if (!heldByLock(window)) {
            sendWindowTo(window, fill, layout, companions);
        }
        this.subWindows.close(snapLayoutsOut());
    }

    private void sendWindowTo(Window window, Window.ScreenFill fill,
                              Window.ScreenFill[] layout,
                              Map<String, Window.ScreenFill> companions) {
        for (Map.Entry<String, Window.ScreenFill> companion
                : companions.entrySet()) {
            Window other = WindowLayout.window(companion.getKey());
            if (other != null && !other.isLocked()) {
                WindowLayout.takeFill(other, companion.getValue());
            }
        }
        WindowLayout.takeFill(window, fill);
        if (companions.isEmpty()) {
            this.snapAssist.offer(window.getId(), layout, fill);
        }
    }

    private SubWindow snapLayoutsOut() {
        SubWindow out = this.subWindows.find(SnapLayoutsWindow.KIND, "");
        return out != null && out.isOpen() ? out : null;
    }

    private void openSnapLayouts(Window window, SubWindow menu,
                                 boolean byPointer, boolean byKeys) {
        LostTalesUiHitBox room = window == null ? null
                : this.subWindows.roomOf(window.getId());
        SubWindowAnchor control = window == null || menu != null ? null
                : fullscreenControl(window);
        if (room == null || (menu == null && control == null)) {
            return;
        }
        this.snapLayouts.aim(window.getId(), byPointer, byKeys);
        this.snapLayouts.takeNewSize();
        int width = this.snapLayouts.naturalWidth();
        int height = this.snapLayouts.naturalHeight(width);
        this.snapAwaySince = 0L;
        SubWindow front = this.subWindows.focused();
        SubWindow opened = this.subWindows.open(SnapLayoutsWindow.KIND, "",
                this.snapLayouts, window.getId(), menu != null
                        ? SubWindowAnchor.contentBoxBeside(menu.box(), width,
                                height, room)
                        : control.contentBoxFor(width, height, room));
        this.subWindows.refit(opened);
        if (byPointer) {
            if (front != null && front != opened) {
                this.subWindows.focus(front);
            } else {
                this.subWindows.blur();
            }
        }
    }

    private SubWindowAnchor fullscreenControl(Window window) {
        WindowFrame frame = WindowFrame.find(window.getId());
        TabRow.Row row = frame == null || !frame.drawn ? null
                : rowFor(window, frame, WindowOpening.sample());
        if (row == null) {
            return null;
        }
        LostTalesUiHitBox control = frame.tabBar.fullscreenControlBox(row);
        return SubWindowAnchor.inward((int)Math.floor(control.left),
                (int)Math.floor(control.top), (int)Math.ceil(control.right()),
                (int)Math.ceil(control.bottom()), frame, this.width,
                this.height);
    }

    void toggleSnapLayouts(Window window, SubWindow menu) {
        if (heldByLock(window)) {
            return;
        }
        SubWindow out = snapLayoutsOut();
        if (out != null && window.getId().equals(this.snapLayouts.windowId())) {
            this.subWindows.close(out);
            return;
        }
        openSnapLayouts(window, menu, false, false);
    }

    private void followSnapLayouts() {
        long now = System.nanoTime();
        SubWindow out = snapLayoutsOut();
        if (out != null && this.snapLayouts.takeNewSize()) {
            this.subWindows.refit(out);
        }
        Window control = null;
        if (!this.gestures.isDragging() && !isEmpty()
                && this.hover.is(WindowHover.Kind.TAB_ROW)
                && this.hover.tabHit != null
                && this.hover.tabHit.kind == TabRow.HitKind.WINDOW_FULLSCREEN
                && this.hover.window != null
                && !this.hover.window.isLocked()) {
            control = this.hover.window;
        }
        if (this.gestures.isDragging() && out != null
                && this.snapLayouts.goesWithPointer()) {
            this.subWindows.close(out);
            out = null;
        }
        String resting = control == null ? null : control.getId();
        if (resting == null) {
            this.snapRestingOn = null;
            this.snapRestPressed = false;
        } else if (!resting.equals(this.snapRestingOn)) {
            this.snapRestingOn = resting;
            this.snapRestingSince = now;
            this.snapRestPressed = false;
        }
        boolean aimedHere = out != null && resting != null
                && resting.equals(this.snapLayouts.windowId());
        if (out != null && this.snapLayouts.goesWithPointer()) {
            boolean near = aimedHere || this.hover.subWindow == out;
            if (near) {
                this.snapAwaySince = 0L;
            } else if (this.snapAwaySince == 0L) {
                this.snapAwaySince = now;
            } else if (now - this.snapAwaySince
                    >= SnapLayoutsWindow.CLOSE_NANOS) {
                this.subWindows.close(out);
                out = null;
            }
        }
        if (control != null && !aimedHere && !this.snapRestPressed
                && now - this.snapRestingSince >= SnapLayoutsWindow.OPEN_NANOS) {
            openSnapLayouts(control, null, true, false);
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        double mouseX = Mouse.getEventX() * (double)this.width
                / this.mc.displayWidth;
        double mouseY = this.height - Mouse.getEventY() * (double)this.height
                / this.mc.displayHeight - 1.0D;
        int lines = WheelStep.lines(wheel, isShiftKeyDown());
        WindowHover under = hoverAt(mouseX, mouseY);
        if (under.subWindow != null) {
            under.subWindow.content.scrollBy(-lines);
            return;
        }
        if (under.is(WindowHover.Kind.PAGE)) {
            OtherPage page = under.otherSide ? under.frame.splitPage : under.frame.page;
            if (under.otherSide && page == null) {
                for (ScreenPart part : this.parts) {
                    part.scrollBeside(under.frame, lines);
                }
                return;
            }
            PageContent content = WindowPages.contentOf(page);
            LostTalesUiHitBox exact = WindowDrawing.boxOfPage(under.frame, page);
            if (content != null && exact != null) {
                LostTalesUiHitBox whole = WindowDrawing.wholeBox(exact);
                content.scroll(whole, mouseX - (exact.left - whole.left),
                        mouseY - (exact.top - whole.top), -lines);
            }
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.wheel(under, mouseX, mouseY, lines)) {
                return;
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        this.depthTestAtStart = depthTest;
        if (depthTest) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        try {
            drawAll(mouseX, mouseY, partialTicks);
        } finally {
            if (depthTest) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
            }
        }
    }

    private void drawAll(int mouseX, int mouseY, float partialTicks) {
        for (ScreenPart part : this.parts) {
            part.beginFrame();
        }
        syncPageFocus();
        syncTypingFocus();
        for (ScreenPart part : this.parts) {
            part.beforeHover();
        }
        this.gestures.advance(mouseX, mouseY);
        if (this.subWindows.isHolding()) {
            this.subWindows.drag(pointerX(), pointerY());
        }
        double pointerX = pointerX();
        double pointerY = pointerY();
        this.hover = hoverAt(pointerX, pointerY);
        followSnapLayouts();
        for (ScreenPart part : this.parts) {
            part.hovered(this.hover);
        }
        this.regions.reset();
        this.hoverTip = tipFor(this.hover);
        this.hoverTipX = mouseX;
        this.hoverTipY = mouseY;
        LostTalesGuiRegionBlur.getInstance().capture(this.mc, partialTicks,
                LostTalesConfig.windowBackgroundBlur
                        && LostTalesConfig.enableGuiBackgroundBlur
                        ? (float)LostTalesConfig.guiBlurStrength : 0.0F);
        for (ScreenPart part : this.parts) {
            part.beforeWindows(pointerX, pointerY);
        }
        stackWindows(WindowLayout.stacked());
        this.subWindows.beginFrame();
        drawWindows(mouseX, mouseY, pointerX, pointerY, partialTicks);
        for (ScreenPart part : this.parts) {
            part.afterWindows();
        }
        if (this.subWindowsToRestore) {
            this.subWindowsToRestore = false;
            restoreSubWindows();
        }
        boolean empty = isEmpty();
        boolean typing = !empty && hasField();
        this.menus.refresh();
        for (ScreenPart part : this.parts) {
            part.drawUnderSubWindows(empty, typing, pointerX, pointerY);
        }
        this.notice.draw(this.fontRendererObj, this.width, System.nanoTime());
        this.subWindows.draw(this.mc, this.fontRendererObj, this.regions,
                this.hover, pointerX, pointerY, empty, null);
        for (ScreenPart part : this.parts) {
            part.drawOverSubWindows(typing, pointerX, pointerY, mouseX,
                    mouseY);
        }
        drawIdentityCard(mouseX, mouseY);
        this.gestures.drawLineUpEdge();
        float shownOpacity = WindowOpening.sample().getOpacity();
        this.snapAssist.layOut(this.mc, this.fontRendererObj, this.width,
                this.height);
        this.snapAssist.draw(this.mc, this.fontRendererObj, this.regions,
                this.hover.is(WindowHover.Kind.SNAP_ASSIST)
                        ? this.hover.assistCard : null, shownOpacity);
        boolean screenTip = this.hoverTip.length() > 0;
        PointerTip tip = screenTip
                ? PointerTip.of(this.fontRendererObj, this.hoverTip)
                : SubWindows.tip(this.fontRendererObj, this.hover);
        String tipKey = tip == null ? ""
                : screenTip ? "screen:" + tip.key()
                : SubWindows.tipKey(this.hover, tip);
        float tipShare = this.tipTiming.share(tipKey, System.nanoTime());
        if (drawFirstTip()) {
            return;
        }
        if (tip != null) {
            tip.draw(this.fontRendererObj, this.hoverTipX, this.hoverTipY,
                    this.width, tipShare);
        }
    }

    private void drawIdentityCard(int mouseX, int mouseY) {
        if (!this.hover.is(WindowHover.Kind.BAR) || this.hover.frame == null
                || this.hover.barItem == null
                || this.hover.barItem.kind != BarItem.Kind.IDENTITY
                || this.hover.listRow >= 0) {
            return;
        }
        OtherPage page = this.hover.frame.page;
        for (ScreenPart part : this.parts) {
            if (part.identityMenuOut(page)) {
                return;
            }
        }
        for (ScreenPart part : this.parts) {
            if (part.drawIdentityCard(page, mouseX, mouseY)) {
                return;
            }
        }
    }

    private WindowFrame firstTipFrame() {
        if (FirstTips.current() == null || isEmpty()) {
            return null;
        }
        Window window = keysWindow();
        WindowFrame frame = window == null ? null
                : WindowFrame.find(window.getId());
        return frame != null && frame.drawn ? frame : null;
    }

    private boolean drawFirstTip() {
        WindowFrame frame = firstTipFrame();
        if (frame == null) {
            return false;
        }
        FirstTips.Tip tip = FirstTips.current();
        LostTalesUiHitBox target = firstTipTarget(tip, frame);
        String words = tip == FirstTips.Tip.SWITCHER
                ? StatCollector.translateToLocalFormatted(
                        "gui.losttales.window.tips.switcher",
                        WindowKeys.commandName() + "+K")
                : StatCollector.translateToLocal(
                        "gui.losttales.window.tips." + tip.id);
        String next = StatCollector.translateToLocalFormatted(
                "gui.losttales.window.tips.next",
                Integer.valueOf(tip.ordinal() + 1),
                Integer.valueOf(FirstTips.Tip.values().length));
        int width = Math.max(this.fontRendererObj.getStringWidth(words),
                this.fontRendererObj.getStringWidth(next))
                + 2 * WindowStyle.POPUP_INSET;
        int height = WindowStyle.POPUP_LINE_HEIGHT + FIRST_TIP_LINE;
        double x;
        double y;
        if (target == null) {
            LostTalesUiHitBox box = frame.drawnBox();
            x = box.left + (box.width - width) / 2.0D;
            y = frame.historyTop() + (frame.barTop() - frame.historyTop()
                    - height) / 2.0D;
        } else {
            x = target.left + target.width / 2.0D - width / 2.0D;
            y = tip == FirstTips.Tip.IDENTITY
                    ? target.top - FIRST_TIP_GAP - height
                    : target.bottom() + FIRST_TIP_GAP;
        }
        double exactLeft = Math.max(2.0D, Math.min(this.width - width - 2.0D, x));
        double exactTop = Math.max(2.0D, Math.min(this.height - height - 2.0D, y));
        int left = (int)Math.floor(exactLeft);
        int top = (int)Math.floor(exactTop);
        float opacity = WindowOpening.sample().getOpacity();
        if (target != null) {
            drawRing(target.grown(1.0D), opacity);
        }
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef((float)(exactLeft - left),
                    (float)(exactTop - top), 0.0F);
            WindowStyle.drawPopup(left, top, left + width, top + height,
                    opacity);
            LostTalesUiInk.beginContent();
            int alpha = Math.round(255.0F * opacity);
            LostTalesUiInk.drawText(this.fontRendererObj, words,
                    left + WindowStyle.POPUP_INSET,
                    top + WindowStyle.POPUP_INSET, LostTalesUiInk.IVORY, alpha);
            LostTalesUiInk.drawText(this.fontRendererObj, next,
                    left + WindowStyle.POPUP_INSET,
                    top + WindowStyle.POPUP_INSET + FIRST_TIP_LINE,
                    WindowStyle.asideRgb(), alpha);
        } finally {
            GL11.glPopMatrix();
        }
        return true;
    }

    private LostTalesUiHitBox firstTipTarget(FirstTips.Tip tip,
                                             WindowFrame frame) {
        if (tip == FirstTips.Tip.LOCK || tip == FirstTips.Tip.PLUS) {
            Window window = WindowLayout.window(frame.windowId);
            TabRow.Row row = window == null ? null
                    : rowFor(window, frame, WindowOpening.sample());
            if (row == null) {
                return null;
            }
            return tip == FirstTips.Tip.LOCK
                    ? frame.tabBar.lockControlBox(row)
                    : frame.tabBar.newPageControlBox(row);
        }
        if (tip == FirstTips.Tip.IDENTITY) {
            for (ScreenPart part : this.parts) {
                LostTalesUiHitBox box = part.tipTarget(tip.id);
                if (box != null) {
                    return box;
                }
            }
        }
        return null;
    }

    private static void drawRing(LostTalesUiHitBox box, float opacity) {
        int colour = LostTalesUiInk.argb(LostTalesUiTheme.accentRgb(),
                Math.round(255.0F * opacity));
        float left = (float)box.left;
        float top = (float)box.top;
        float right = (float)box.right();
        float bottom = (float)box.bottom();
        LostTalesUiInk.fillRect(left, top, right, top + 1.0F, colour);
        LostTalesUiInk.fillRect(left, bottom - 1.0F, right, bottom, colour);
        LostTalesUiInk.fillRect(left, top + 1.0F, left + 1.0F,
                bottom - 1.0F, colour);
        LostTalesUiInk.fillRect(right - 1.0F, top + 1.0F, right,
                bottom - 1.0F, colour);
    }

    private void restoreSubWindows() {
        for (SubWindowPlaces.Reopening open : SubWindowPlaces.openAtClose()) {
            if (this.menus.restore(open)) {
                continue;
            }
            if (open.kind == ViewsWindow.KIND) {
                this.subWindows.reopen(open, this.views);
                continue;
            }
            if (open.kind == SnapLayoutsWindow.KIND) {
                if (open.state instanceof String) {
                    this.snapLayouts.aim((String)open.state, false, false);
                    this.subWindows.reopen(open, this.snapLayouts);
                }
                continue;
            }
            for (ScreenPart part : this.parts) {
                if (part.reopen(open)) {
                    break;
                }
            }
        }
        this.subWindows.blur();
    }

    public double pointerX() {
        return WindowPlacement.preciseMouseX(this.mc, this.width);
    }

    public double pointerY() {
        return WindowPlacement.preciseMouseY(this.mc, this.height);
    }

    private void drawWindows(int mouseX, int mouseY, double pointerX,
                             double pointerY, float partialTicks) {
        LostTalesGuiAnimationSample opening = WindowOpening.sample();
        List<Window> windows = WindowLayout.stacked();
        if (searchedPage() == null) {
            WindowSearch.releaseUnless(inputWindowId());
        }
        if (WindowSearch.isOpen() && !WindowSearch.typesFor(
                WindowSearch.frontOf(WindowSearch.windowId()))) {
            WindowSearch.release();
        }
        if (!WindowSearch.isOpen() && this.toolStrip.fieldFocused()) {
            this.toolStrip.setText("");
            focusSearch(false);
        }
        String previewed = this.gestures.snapPreview().windowId();
        String typed = !isEmpty() && hasField() ? typedWindowId() : null;
        List<OtherPage> drawnPages = new ArrayList<OtherPage>();
        Borderless.follow();
        this.dent.beginFrame();
        for (int index = 0; index < windows.size(); index++) {
            Window window = windows.get(index);
            WindowFrame frame = WindowFrame.of(window);
            if (window.getId().equals(previewed)) {
                drawSnapPreview(window, opening);
            }
            frame.stackShare = this.stackFade.shareOf(window.getId());
            LostTalesGuiAnimationSample shown = PinnedWindows.entrance(
                    window, opening).withOpacity(frame.appearShare());
            frame.advanceFill(Borderless.fillOf(window));
            frame.fillWithPage(WindowPlacement.filledBox(window, this.mc,
                    this.width, this.height));
            boolean cut = false;
            boolean drawn = false;
            try {
                try {
                    layOutWindow(window, frame, shown);
                    LostTalesUiHitBox filled = WindowDrawing.filledCut(frame);
                    cut = filled != null && frame.drawn
                            && LostTalesUiClip.beginOuter(this.mc, filled);
                    drawn = drawWindow(window, frame, shown, mouseX, mouseY,
                            pointerX, pointerY, partialTicks, drawnPages);
                } finally {
                    LostTalesUiClip.endOuter(cut);
                }
                if (drawn) {
                    WindowDrawing.drawFilledRing(this.mc, frame, shown);
                    if (Borderless.isOn(window)) {
                        this.dent.draw(frame, window,
                                this.hover.is(WindowHover.Kind.DENT)
                                        && this.hover.window == window
                                        ? this.hover.dentPart : null,
                                frame.contentShare() * shown.getOpacity(),
                                this.regions);
                    }
                    if (window.getId().equals(typed)) {
                        for (ScreenPart part : this.parts) {
                            part.drawLiveBar(pointerX, pointerY);
                        }
                    }
                }
            } finally {
                WindowDrawing.endStackFade(this.mc, frame);
            }
            if (!drawn) {
                continue;
            }
            SnapPreview.Pane split = this.gestures.splitPane(window.getId());
            if (split != null) {
                SnapPreview.draw(this.mc, split, opening.getOpacity());
            }
            this.subWindows.draw(this.mc, this.fontRendererObj,
                    this.regions, this.hover, pointerX, pointerY, false,
                    window.getId());
        }
        for (OtherPage left : this.shownPages) {
            if (!drawnPages.contains(left)) {
                left.content().hidden();
            }
        }
        this.shownPages.clear();
        this.shownPages.addAll(drawnPages);
    }

    private void stackWindows(List<Window> windows) {
        List<Object> keys = new ArrayList<Object>();
        List<LostTalesUiHitBox> boxes = new ArrayList<LostTalesUiHitBox>();
        for (Window window : windows) {
            WindowFrame frame = WindowFrame.find(window.getId());
            keys.add(window.getId());
            boxes.add(frame != null && frame.drawn ? frame.drawnBox() : null);
            this.subWindows.addToStack(window.getId(), keys, boxes);
        }
        this.subWindows.addToStack(null, keys, boxes);
        Object pointed = this.hover.subWindow != null ? this.hover.subWindow
                : this.hover.window == null ? null : this.hover.window.getId();
        this.stackFade.advance(keys, boxes, pointed, System.nanoTime());
    }

    private boolean drawWindow(Window window, WindowFrame frame,
                               LostTalesGuiAnimationSample shown, int mouseX,
                               int mouseY, double pointerX, double pointerY,
                               float partialTicks, List<OtherPage> drawnPages) {
        TabRow.Row row = rowFor(window, frame, shown);
        if (row == null) {
            return false;
        }
        boolean furniture = frame.contentShare() < 1.0F;
        boolean page = frame.page != null;
        PageContent pageContent = WindowPages.contentOf(frame.page);
        if (pageContent != null) {
            pageContent.search(WindowSearch.wordsOf(frame.page));
        }
        PageContent besideContent = WindowPages.contentOf(frame.splitPage);
        if (besideContent != null) {
            besideContent.search("");
        }
        // The row is told the same remainder, since its scissors are cut outside this matrix.
        this.toolStrip.prepare(this.fontRendererObj, frame, row);
        if (furniture) {
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(row.fractionX, row.fractionY, 0.0F);
                boolean onRow = this.hover.isOnRowOf(frame);
                frame.tabBar.draw(this.fontRendererObj, this.regions, row,
                        onRow ? pointerX : WindowHover.AWAY,
                        onRow ? pointerY : WindowHover.AWAY,
                        shown.getOpacity());
                if (!page) {
                    for (ScreenPart part : this.parts) {
                        part.searchWindow(window, frame);
                    }
                }
                this.toolStrip.draw(this.fontRendererObj, frame, window,
                        row, shown.getOpacity(),
                        this.hover.is(WindowHover.Kind.TOOL_STRIP)
                                && this.hover.frame == frame
                                ? this.hover.stripPart : null,
                        this.hover.is(WindowHover.Kind.TOOL_STRIP)
                                && this.hover.frame == frame
                                ? this.hover.stripOption : null,
                        new ToolStrip.Out(
                                this.tabMenus.settingsOut(window.getActiveTab()),
                                this.tabMenus.splitOut(window.getActiveTab()),
                                this.tabMenus.helpOut(window.getActiveTab()),
                                this.tabMenus.overflowOut(window.getActiveTab()),
                                this.tabMenus.optionOut(window.getActiveTab())));
            } finally {
                GL11.glPopMatrix();
            }
            WindowDrawing.drawFrameSurface(this.mc, frame, shown);
        }
        if (page) {
            drawnPages.add(frame.page);
            if (!this.shownPages.contains(frame.page)) {
                frame.page.content().shown();
            }
            if (frame.splitPage != null) {
                drawnPages.add(frame.splitPage);
                if (!this.shownPages.contains(frame.splitPage)) {
                    frame.splitPage.content().shown();
                }
            }
            drawPage(frame, shown, pointerX, pointerY, partialTicks);
            if (frame.splitOther != null && frame.splitPage == null) {
                for (ScreenPart part : this.parts) {
                    part.drawBeside(window, frame, frame.splitOther,
                            WindowDrawing.otherSideBox(frame), shown);
                }
            }
            if (furniture) {
                WindowDrawing.drawBottomRule(this.mc, frame, shown);
                WindowDrawing.drawFrameEdges(this.mc, frame, shown);
                this.bar.draw(this.mc, this.fontRendererObj, frame,
                        frame.page.content(), this.regions, shown,
                        this.hover.is(WindowHover.Kind.BAR)
                                && this.hover.frame == frame
                                ? new WindowBar.Hit(this.hover.barItem,
                                        this.hover.listRow) : null);
            }
            drawAnswer(frame, frame.page.content(), shown);
        } else {
            if (frame.splitPage != null) {
                drawnPages.add(frame.splitPage);
                if (!this.shownPages.contains(frame.splitPage)) {
                    frame.splitPage.content().shown();
                }
            }
            boolean onOther = this.hover.is(WindowHover.Kind.PAGE)
                    && this.hover.frame == frame && this.hover.otherSide
                    || frame.splitPage != null && frame.splitPage.equals(this.pressedPage);
            WindowDrawing.drawSplitPage(this.mc, frame, shown,
                    onOther ? pointerX : WindowHover.AWAY,
                    onOther ? pointerY : WindowHover.AWAY, partialTicks,
                    this.depthTestAtStart);
            for (ScreenPart part : this.parts) {
                part.drawWindowFoot(window, frame, shown, mouseX, mouseY);
            }
        }
        return true;
    }

    private void layOutWindow(Window window, WindowFrame frame,
                              LostTalesGuiAnimationSample shown) {
        WindowPage front = WindowFrame.activeTab(window,
                WindowFrame.visibleTabs(window));
        if (front instanceof OtherPage) {
            WindowDrawing.layOutPage(this.mc, window, frame, (OtherPage)front,
                    this.width, this.height, shown);
            return;
        }
        for (ScreenPart part : this.parts) {
            if (part.drawWindow(window, shown)) {
                return;
            }
        }
        frame.drawn = false;
    }

    private String inputWindowId() {
        for (ScreenPart part : this.parts) {
            String id = part.inputWindowId();
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    private void drawSnapPreview(Window window,
                                 LostTalesGuiAnimationSample opening) {
        SnapPreview preview = this.gestures.snapPreview();
        WindowFrame.of(window).advanceFill(Borderless.fillOf(window));
        SnapPreview.Pane pane = preview.advance(this.mc,
                WindowPlacement.windowBounds(window, this.mc, this.width,
                        this.height), this.width, this.height);
        if (pane != null) {
            SnapPreview.draw(this.mc, pane,
                    preview.opacity() * opening.getOpacity());
        }
    }

    public TabRow.Row rowFor(Window window, WindowFrame frame,
                             LostTalesGuiAnimationSample opening) {
        if (!frame.drawn) {
            return null;
        }
        List<WindowPage> tabs = WindowFrame.visibleTabs(window);
        if (tabs.isEmpty()) {
            return null;
        }
        TabRow.Row row = WindowDrawing.rowOf(window, frame, tabs);
        row.marked = TabSelection.selectedIn(window);
        row.lockLit = isLockLit(window);
        row.moving = this.gestures.isMovingWindow(window.getId());
        row.resizing = this.gestures.isResizingWindow(window.getId());
        row.gliding = frame.isFillGliding();
        row.closable = WindowLayout.isOpen(row.selected);
        row.fullscreenShare = frame.fullShare();
        row.closedMark = restorableMark();
        row.viewsOpen = viewsOut();
        row.searchOpen = this.menus.isOpenFor(SubWindowKind.TAB_SEARCH,
                window.getId());
        row.optionsOpen = null;
        for (WindowPage tab : window.getTabs()) {
            if (this.tabMenus.optionsOut(tab)) {
                row.optionsOpen = tab;
            }
        }
        WindowGestures.TabDrag tabDrag = this.gestures.activeTabDrag();
        if (tabDrag != null
                && window.getId().equals(tabDrag.detachedWindowId)) {
            row.moving = true;
        } else if (tabDrag != null && window.contains(tabDrag.tab)) {
            row.dragging = tabDrag.tab;
            row.draggedGroup = tabDrag.group;
            row.draggedLeft = tabDrag.pointerX - tabDrag.grabOffsetX;
            row.draggedLeftExact = WindowPlacement.preciseMouseX(this.mc,
                    this.width) - row.fractionX - tabDrag.grabOffsetX;
        }
        return row;
    }

    private TabMark restorableMark() {
        for (ScreenPart part : this.parts) {
            TabMark mark = part.restorableMark();
            if (mark != null && mark != TabMark.NONE) {
                return mark;
            }
        }
        return TabMark.NONE;
    }

    private void drawPage(WindowFrame frame, LostTalesGuiAnimationSample shown,
                          double pointerX, double pointerY,
                          float partialTicks) {
        boolean onPage = this.hover.is(WindowHover.Kind.PAGE)
                && this.hover.frame == frame && !this.hover.otherSide
                || frame.page.equals(this.pressedPage);
        boolean onOther = frame.splitPage != null
                && (this.hover.is(WindowHover.Kind.PAGE)
                        && this.hover.frame == frame && this.hover.otherSide
                        || frame.splitPage.equals(this.pressedPage));
        WindowDrawing.drawPage(this.mc, frame, shown,
                onPage ? pointerX : WindowHover.AWAY,
                onPage ? pointerY : WindowHover.AWAY,
                onOther ? pointerX : WindowHover.AWAY,
                onOther ? pointerY : WindowHover.AWAY, partialTicks,
                this.depthTestAtStart);
    }

    private void pressPage(WindowHover press, double x, double y,
                           int button) {
        if (press.frame == null) {
            return;
        }
        if (press.otherSide && press.frame.splitPage == null) {
            if (press.frame.splitOther != null) {
                selectTab(press.frame.splitOther);
            }
            return;
        }
        OtherPage page = press.otherSide ? press.frame.splitPage : press.frame.page;
        PageContent content = WindowPages.contentOf(page);
        LostTalesUiHitBox exact = WindowDrawing.boxOfPage(press.frame, page);
        if (content == null || exact == null) {
            return;
        }
        WindowLayout.raise(press.frame.windowId);
        if (press.otherSide) {
            selectTab(page);
        }
        focusPage(page);
        LostTalesUiHitBox whole = WindowDrawing.wholeBox(exact);
        this.pressedPage = page;
        this.pressedPageButton = button;
        content.mousePressed(this.mc, whole, x - (exact.left - whole.left),
                y - (exact.top - whole.top), button);
        syncTypingFocus();
    }

    private double[] onPressedPage(double x, double y) {
        Window window = WindowLayout.windowOf(this.pressedPage);
        WindowFrame frame = window == null ? null
                : WindowFrame.find(window.getId());
        LostTalesUiHitBox exact = frame == null || !frame.drawn ? null
                : WindowDrawing.boxOfPage(frame, this.pressedPage);
        if (exact == null) {
            return null;
        }
        LostTalesUiHitBox whole = WindowDrawing.wholeBox(exact);
        return new double[] {x - (exact.left - whole.left),
                y - (exact.top - whole.top), whole.left, whole.top,
                whole.width, whole.height};
    }

    private static LostTalesUiHitBox boxOf(double[] at) {
        return new LostTalesUiHitBox(at[2], at[3], at[4], at[5]);
    }

    private static WindowHover pageHoverAt(double x, double y) {
        WindowFrame front = WindowFrame.drawnAt(x, y);
        if (front == null || front.page == null && front.split == null) {
            return null;
        }
        LostTalesUiHitBox divider = WindowDrawing.dividerBox(front);
        if (divider != null && divider.contains(x, y)) {
            WindowHover hover = new WindowHover(WindowHover.Kind.DIVIDER);
            hover.frame = front;
            hover.window = WindowLayout.window(front.windowId);
            return hover;
        }
        boolean otherSide = false;
        LostTalesUiHitBox exact = front.page == null ? null
                : WindowDrawing.pageBox(front);
        if (exact == null || !exact.contains(x, y)) {
            exact = WindowDrawing.otherSideBox(front);
            if (exact == null || !exact.contains(x, y)) {
                return null;
            }
            otherSide = true;
        }
        WindowHover hover = new WindowHover(WindowHover.Kind.PAGE);
        hover.frame = front;
        hover.window = WindowLayout.window(front.windowId);
        hover.otherSide = otherSide;
        PageContent content = WindowPages.contentOf(
                otherSide ? front.splitPage : front.page);
        LostTalesUiHitBox whole = WindowDrawing.wholeBox(exact);
        if (content == null) {
            hover.acts = true;
            return hover;
        }
        hover.acts = content != null && content.acts(whole,
                x - (exact.left - whole.left), y - (exact.top - whole.top));
        return hover;
    }

    private WindowHover barHoverAt(double x, double y) {
        WindowFrame front = WindowFrame.drawnAt(x, y);
        PageContent content = front == null ? null
                : WindowPages.contentOf(front.page);
        WindowBar.Hit hit = content == null ? null
                : this.bar.hitAt(this.fontRendererObj, front, content, x, y);
        if (hit == null) {
            return null;
        }
        WindowHover hover = new WindowHover(WindowHover.Kind.BAR);
        hover.frame = front;
        hover.window = WindowLayout.window(front.windowId);
        hover.barItem = hit.item;
        hover.listRow = hit.offer;
        if (hit.item != null && hit.offer < 0) {
            hover.greyedWhy = hit.item.greyedWhy();
        }
        return hover;
    }

    private void pressBar(WindowHover press, int button) {
        OtherPage page = press.frame == null ? null : press.frame.page;
        PageContent content = WindowPages.contentOf(page);
        if (content == null) {
            return;
        }
        WindowLayout.raise(press.frame.windowId);
        focusPage(page);
        BarItem.Kind kind = press.barItem == null ? null : press.barItem.kind;
        if (kind == BarItem.Kind.TAB) {
            if (button == 0 || button == 1) {
                walkTabs(WindowLayout.window(press.frame.windowId),
                        button == 0 ? 1 : -1);
            }
            return;
        }
        if (kind == BarItem.Kind.IDENTITY) {
            if (button == 0 && press.barItem.isAvailable()) {
                pressIdentity(press.frame, page, content);
            }
            syncTypingFocus();
            return;
        }
        if (button == 0 && press.barItem != null
                && (press.listRow >= 0 || press.barItem.isAvailable())) {
            content.barPressed(press.barItem.id, press.listRow);
        }
        syncTypingFocus();
    }

    private void pressIdentity(WindowFrame frame, OtherPage page,
                               PageContent content) {
        LostTalesUiHitBox box = this.bar.identityBox(this.fontRendererObj,
                frame, content);
        if (box == null) {
            return;
        }
        SubWindowAnchor anchor = SubWindowAnchor.inward(
                (int)Math.floor(box.left), (int)Math.floor(box.top),
                (int)Math.floor(box.right()), (int)Math.floor(box.bottom()),
                frame, this.width, this.height);
        for (ScreenPart part : this.parts) {
            if (part.pressIdentity(page, anchor)) {
                return;
            }
        }
    }

    public boolean ask(OtherPage page, String title, String detail,
                       String confirmLabel, Runnable action) {
        String key = page.id();
        SubWindow asking = this.subWindows.find(SubWindowKind.QUESTION, key);
        QuestionWindow question = asking != null
                && asking.content instanceof QuestionWindow
                ? (QuestionWindow)asking.content : new QuestionWindow();
        question.ask(title, detail, confirmLabel, action);
        return openOverPage(page, SubWindowKind.QUESTION, key,
                question) != null;
    }

    public NamingWindow naming(String key) {
        SubWindow out = this.subWindows.find(NamingWindow.KIND, key);
        return out != null && out.content instanceof NamingWindow
                ? (NamingWindow)out.content : new NamingWindow();
    }

    public boolean isNaming(String key, Object about) {
        SubWindow out = this.subWindows.find(NamingWindow.KIND, key);
        return out != null && out.isOpen() && out.content instanceof NamingWindow
                && about != null && about.equals(((NamingWindow)out.content).about());
    }

    public void stopNaming(String key) {
        SubWindow out = this.subWindows.find(NamingWindow.KIND, key);
        if (out != null && out.isOpen()) {
            this.subWindows.close(out);
        }
    }

    public void nameBeside(SubWindow sibling, String key, NamingWindow naming) {
        int width = naming.naturalWidth();
        LostTalesUiHitBox box = SubWindowAnchor.contentBoxBeside(sibling.box(), width,
                naming.naturalHeight(width), this.subWindows.roomOf(sibling.parentId));
        openNaming(key, naming, sibling.parentId, box);
    }

    public boolean nameOverPage(OtherPage page, String key, NamingWindow naming) {
        return openOverPage(page, NamingWindow.KIND, key, naming) != null;
    }

    private void openNaming(String key, NamingWindow naming, String windowId,
                            LostTalesUiHitBox box) {
        this.subWindows.open(NamingWindow.KIND, key, naming, windowId, box);
        leavePage();
        syncTypingFocus();
    }

    private void drawAnswer(WindowFrame frame, PageContent content,
                            LostTalesGuiAnimationSample shown) {
        PageAnswer answer = content.lastAnswer();
        float share = answer.shown(System.nanoTime());
        if (share <= 0.0F) {
            return;
        }
        int rgb;
        switch (answer.kind()) {
            case REFUSED:
            case FAULT:
                rgb = LostTalesColors.rgb(LostTalesColors.RED);
                break;
            case WORKING:
                rgb = WindowStyle.asideRgb();
                break;
            default:
                rgb = LostTalesUiInk.IVORY;
                break;
        }
        float rise = answer.isStanding() ? (1.0F - share) * Motions.param(
                MotionIds.WINDOW_ANSWER, "rise", 3.0F) : 0.0F;
        WindowNotice.drawLine(this.fontRendererObj, answer.words(), rgb,
                frame.drawnLeft() + (frame.boxRight - frame.boxLeft) / 2.0D,
                frame.barTop(), WindowBar.entranceOffset(), this.width,
                share * shown.getOpacity(), rise);
    }

    void nudgeLock(Window window) {
        if (window == null) {
            return;
        }
        this.lockNudgeWindowId = window.getId();
        this.lockNudgeNanos = System.nanoTime();
        showNotice(window.getId(), StatCollector.translateToLocal(
                "gui.losttales.window.locked.notice"));
    }

    public boolean heldByLock(Window window) {
        if (window == null || !window.isLocked()) {
            return false;
        }
        nudgeLock(window);
        return true;
    }

    private boolean isLockLit(Window window) {
        return window.getId().equals(this.lockNudgeWindowId)
                && System.nanoTime() - this.lockNudgeNanos < LOCK_NUDGE_NANOS;
    }

    private void sayWhyGreyed(WindowHover press) {
        String windowId = press.window != null ? press.window.getId()
                : press.frame != null ? press.frame.windowId
                : press.subWindow != null ? press.subWindow.parentId : null;
        showNotice(windowId, press.greyedWhy);
    }

    public void sayWhyGreyedHere(String why) {
        WindowFrame frame = WindowFrame.drawnAt(pointerX(), pointerY());
        showNotice(frame == null ? null : frame.windowId, why);
    }

    public void showNotice(String windowId, String text) {
        WindowFrame frame = windowId == null ? null
                : WindowFrame.find(windowId);
        if (frame != null && frame.drawn) {
            this.notice.show(text, frame.drawnLeft()
                    + (frame.boxRight - frame.boxLeft) / 2.0D,
                    frame.barTop());
        } else {
            this.notice.show(text, this.width / 2.0D,
                    this.height - WindowPlacement.TOOL_STRIP_HEIGHT);
        }
    }

    public SubWindow openOverPage(OtherPage page, SubWindowKind kind, String key,
                                  SubWindowContent content) {
        Window window = WindowLayout.windowOf(page);
        WindowFrame frame = window == null ? null
                : WindowFrame.find(window.getId());
        if (frame == null || !frame.drawn) {
            return null;
        }
        int width = content.naturalWidth();
        int height = content.naturalHeight(width);
        LostTalesUiHitBox box = WindowDrawing.pageBox(frame);
        SubWindow opened = this.subWindows.open(kind, key, content,
                window.getId(), new LostTalesUiHitBox(
                        Math.floor(box.left + (box.width - width) / 2.0D),
                        Math.floor(box.top + (box.height - height) / 2.0D),
                        width, height));
        leavePage();
        syncTypingFocus();
        return opened;
    }

    public void openSearchFor(OtherPage page) {
        Window window = WindowLayout.windowOf(page);
        if (window != null) {
            searchIn(window);
        }
    }

    public WindowHover hoverAt(double x, double y) {
        if (this.gestures.isDragging() || this.subWindows.isDragging()) {
            return WindowHover.NONE;
        }
        SnapAssist.Card card = this.snapAssist.cardAt(x, y);
        if (card != null) {
            WindowHover hover = new WindowHover(WindowHover.Kind.SNAP_ASSIST);
            hover.assistCard = card;
            return hover;
        }
        BorderlessDent.Hit dented = this.dent.hitAt(x, y);
        WindowFrame dentedFrame = dented == null ? null
                : WindowFrame.drawnAt(x, y);
        if (dented != null && dentedFrame != null
                && dentedFrame.windowId.equals(dented.windowId)) {
            WindowHover hover = new WindowHover(WindowHover.Kind.DENT);
            hover.window = WindowLayout.window(dented.windowId);
            hover.frame = dentedFrame;
            hover.dentPart = dented.part;
            return hover;
        }
        if (isEmpty()) {
            WindowHover sub = this.subWindows.hoverAt(x, y);
            return sub != null ? sub : WindowHover.NONE;
        }
        for (ScreenPart part : this.parts) {
            WindowHover over = part.hoverOverAll(x, y);
            if (over != null) {
                return over;
            }
        }
        WindowHover sub = this.subWindows.hoverAt(x, y);
        if (sub != null) {
            return sub;
        }
        WindowGestures.ResizeTarget edge =
                WindowGestures.resizeUnderPointer(x, y, this.regions);
        if (edge != null && WindowLayout.window(edge.frame.windowId) != null) {
            WindowHover hover = new WindowHover(WindowHover.Kind.RESIZE);
            hover.resize = edge;
            hover.frame = edge.frame;
            return hover;
        }
        WindowHover row = rowHoverAt(x, y);
        if (row != null) {
            return row;
        }
        WindowHover onBar = barHoverAt(x, y);
        if (onBar != null) {
            return onBar;
        }
        WindowHover onPage = pageHoverAt(x, y);
        if (onPage != null) {
            return onPage;
        }
        for (ScreenPart part : this.parts) {
            WindowHover under = part.hoverUnderRows(x, y);
            if (under != null) {
                return under;
            }
        }
        if (this.regions.contains(x, y)) {
            return new WindowHover(WindowHover.Kind.OVERLAY);
        }
        for (ScreenPart part : this.parts) {
            WindowHover in = part.hoverInWindows(x, y);
            if (in != null) {
                return in;
            }
        }
        return WindowHover.NONE;
    }

    private WindowHover rowHoverAt(double x, double y) {
        LostTalesGuiAnimationSample opening = WindowOpening.sample();
        List<Window> windows = WindowLayout.stacked();
        for (int index = windows.size() - 1; index >= 0; index--) {
            Window window = windows.get(index);
            WindowFrame frame = WindowFrame.of(window);
            if (frame.isFilledByPage()) {
                if (frame.drawn && frame.contains(x, y)) {
                    return null;
                }
                continue;
            }
            TabRow.Row row = rowFor(window, frame, opening);
            if (row == null) {
                continue;
            }
            TabRow.Hit hit = row.dragging != null || row.resizing
                    || row.moving
                    ? null : frame.tabBar.hitAt(this.fontRendererObj, row,
                            x, y);
            ToolStrip.Part part = hit != null || row.dragging != null
                    || row.resizing || row.moving ? null
                    : this.toolStrip.partAt(frame, row, x, y);
            if (part != null) {
                WindowHover hover = new WindowHover(WindowHover.Kind.TOOL_STRIP);
                hover.window = window;
                hover.frame = frame;
                hover.row = row;
                hover.stripPart = part;
                hover.greyedWhy = ToolStrip.greyedWhy(part, window);
                if (part == ToolStrip.Part.OPTION) {
                    hover.stripOption = this.toolStrip.optionAt(frame, row,
                            x, y);
                    if (hover.stripOption != null
                            && !hover.stripOption.isAvailable()) {
                        hover.greyedWhy = hover.stripOption.unavailable();
                    }
                }
                return hover;
            }
            if (hit == null && !frame.tabBar.stripContains(
                    this.fontRendererObj, row, x, y)) {
                if (frame.drawn && frame.contains(x, y)) {
                    return null;
                }
                continue;
            }
            WindowHover hover = new WindowHover(hit != null
                    ? WindowHover.Kind.TAB_ROW : WindowHover.Kind.STRIP);
            hover.window = window;
            hover.frame = frame;
            hover.row = row;
            hover.tabHit = hit;
            return hover;
        }
        return null;
    }

    @Override
    public LostTalesPointer.Pose pointerPose(int mouseX, int mouseY) {
        WindowGestures.ResizeEdge resizing = this.gestures.armedResizeEdge();
        if (resizing != null) {
            return WindowGestures.cursorPose(resizing);
        }
        WindowGestures.ContentDrag drag = this.gestures.contentDrag();
        if (drag != null && drag.pose() != null) {
            return drag.pose();
        }
        if (this.subWindows.isDragging()) {
            WindowGestures.ResizeEdge edge = this.subWindows.heldEdge();
            return edge != null ? WindowGestures.cursorPose(edge)
                    : LostTalesPointer.Pose.ARROW;
        }
        return this.gestures.isDragging() ? LostTalesPointer.Pose.ARROW
                : this.hover.pose();
    }

    private String tipFor(WindowHover hover) {
        if (hover.greyedWhy.length() > 0) {
            return "";
        }
        switch (hover.kind) {
            case TAB_ROW:
                return hover.tabHit == null || hover.window == null ? ""
                        : tipFor(hover.tabHit, hover.window);
            case TOOL_STRIP:
                return hover.stripOption != null ? hover.stripOption.tip()
                        : ToolStrip.tipFor(hover.stripPart, hover.window);
            case PAGE: {
                OtherPage page = hover.otherSide ? hover.frame.splitPage : hover.frame.page;
                PageContent content = WindowPages.contentOf(page);
                LostTalesUiHitBox exact = WindowDrawing.boxOfPage(hover.frame, page);
                if (content == null || exact == null) {
                    return "";
                }
                LostTalesUiHitBox whole = WindowDrawing.wholeBox(exact);
                return content.tipAt(whole,
                        pointerX() - (exact.left - whole.left),
                        pointerY() - (exact.top - whole.top));
            }
            case BAR:
                return hover.barItem == null || hover.listRow >= 0 ? ""
                        : hover.barItem.tipText();
            case SUB_WINDOW:
                return hover.tip;
            case SUB_WINDOW_CLOSE:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.sub.close");
            case DENT:
                return dentTip(hover);
            case CONTENT:
                for (ScreenPart part : this.parts) {
                    String tip = part.tipFor(hover);
                    if (tip != null) {
                        return tip;
                    }
                }
                return "";
            default:
                return "";
        }
    }

    private String tipFor(TabRow.Hit hit, Window window) {
        switch (hit.kind) {
            case TAB:
                return hit.tab.title();
            case CLOSE:
                return window.isLocked() ? "" : WindowKeys.withShortcut(
                        StatCollector.translateToLocal(
                                "gui.losttales.window.tab.close"),
                        false, Keyboard.KEY_W);
            case DRAFT:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.tab.draft");
            case OPTIONS:
                return hit.tab.optionsTitle();
            case LOCK:
                return StatCollector.translateToLocal(window.isLocked()
                        ? "gui.losttales.window.tab.unlock"
                        : "gui.losttales.window.tab.lock");
            case VIEWS:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.views.tip");
            case SEARCH:
                return WindowKeys.withShortcut(StatCollector.translateToLocal(
                        "gui.losttales.window.search.tip"),
                        true, Keyboard.KEY_A);
            case WINDOW_MENU:
                return StatCollector.translateToLocal(
                        "gui.losttales.window.menu");
            case WINDOW_FULLSCREEN:
                return window.isLocked() || snapLayoutsOut() != null
                        && window.getId().equals(this.snapLayouts.windowId())
                        ? "" : StatCollector.translateToLocal(
                        window.isFullscreen()
                                ? "gui.losttales.window.exit_fullscreen"
                                : "gui.losttales.window.fullscreen");
            case WINDOW_CLOSE:
                return window.isLocked() ? "" : StatCollector.translateToLocal(
                        "gui.losttales.window.close");
            case NEW_PAGE:
                for (ScreenPart part : this.parts) {
                    String tip = part.newPageTip();
                    if (tip != null) {
                        return tip;
                    }
                }
                return window.isLocked() ? StatCollector.translateToLocal(
                        "gui.losttales.window.tab.new_page_elsewhere")
                        : WindowKeys.withShortcut(StatCollector.translateToLocal(
                                "gui.losttales.window.tab.new_page"),
                                false, Keyboard.KEY_N);
            default:
                return "";
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        this.pressCount++;
        this.tipTiming.pressed();
        if (firstTipFrame() != null && FirstTips.dismiss()) {
            return;
        }
        double x = pointerX();
        double y = pointerY();
        if (this.snapAssist.isOpen()) {
            SnapAssist.Card card = this.snapAssist.cardAt(x, y);
            if (card != null) {
                if (button == 0) {
                    this.snapAssist.take(card);
                }
                return;
            }
            this.snapAssist.close();
        }
        WindowHover press = hoverAt(x, y);
        this.snapRestPressed = true;
        SubWindow pointerLayouts = snapLayoutsOut();
        if (pointerLayouts != null && this.snapLayouts.goesWithPointer()
                && press.subWindow != pointerLayouts) {
            this.subWindows.close(pointerLayouts);
        }
        if (button == 0 && press.greyedWhy.length() > 0) {
            sayWhyGreyed(press);
            return;
        }
        if (this.toolStrip.isFocused()
                && !press.is(WindowHover.Kind.TOOL_STRIP)) {
            releaseSearch();
        }
        if (press.is(WindowHover.Kind.DENT)) {
            if (button == 0 && press.window != null) {
                pressDent(press.window, press.dentPart);
            }
            return;
        }
        if (this.focusedPage != null && !press.is(WindowHover.Kind.PAGE)
                && !press.is(WindowHover.Kind.BAR)) {
            leavePage();
        }
        if (press.subWindow != null) {
            if (press.subWindow.content == this.snapLayouts) {
                this.snapLayouts.hold();
            }
            Window parent = press.subWindow.parentId == null ? null
                    : WindowLayout.window(press.subWindow.parentId);
            if (parent != null) {
                selectWindow(parent);
            }
            this.subWindows.focus(press.subWindow);
            pressSubWindow(press, x, y, button);
            syncTypingFocus();
            return;
        }
        this.subWindows.blur();
        if (isEmpty()) {
            syncTypingFocus();
            return;
        }
        switch (press.kind) {
            case TOOL_STRIP:
                clickToolStrip(press, x, y, button);
                return;
            case PAGE:
                pressPage(press, x, y, button);
                return;
            case DIVIDER:
                if (button == 0) {
                    pressDivider(press);
                }
                return;
            case BAR:
                pressBar(press, button);
                return;
            case RESIZE:
                if (button == 0) {
                    Window edgeWindow = WindowLayout.window(
                            press.resize.frame.windowId);
                    if (edgeWindow != null && !pressEdge(edgeWindow,
                            press.resize, mouseX, mouseY)) {
                        this.gestures.armResize(press.resize, edgeWindow,
                                mouseX, mouseY);
                    }
                    return;
                }
                break;
            default:
                break;
        }
        WindowHover onRow = press.is(WindowHover.Kind.TAB_ROW)
                || press.is(WindowHover.Kind.STRIP) ? press
                : press.is(WindowHover.Kind.RESIZE) ? rowHoverAt(x, y) : null;
        if (onRow != null) {
            if (button == 0) {
                handleRowClick(onRow, mouseX, mouseY);
            } else if (button == 1 && onRow.tabHit == null
                    && !TabRow.inRowBand(onRow.row, y)) {
                rightClickToolStrip(onRow, x);
            } else if (button == 1) {
                handleRowRightClick(onRow, mouseX);
            } else if (button == 2) {
                closeTabFrom(onRow);
            }
            return;
        }
        if (button == 0) {
            TabSelection.clear();
        }
        for (ScreenPart part : this.parts) {
            if (part.pressControl(press, x, y, mouseX, mouseY, button)) {
                return;
            }
        }
        if (press.is(WindowHover.Kind.OVERLAY)) {
            // An overlay owns this spot even when nothing on it was hit. What's underneath must not
            // get the press.
            return;
        }
        for (ScreenPart part : this.parts) {
            part.pressWindows(press, x, y, mouseX, mouseY, button);
        }
    }

    private void pressSubWindow(WindowHover press, double x, double y,
                                int button) {
        switch (press.kind) {
            case SUB_WINDOW_CLOSE:
                if (button == 0) {
                    this.subWindows.close(press.subWindow);
                }
                return;
            case SUB_WINDOW_STRIP:
            case SUB_WINDOW_GRIP:
                if (button == 0) {
                    pressSubWindowStrip(press.subWindow,
                            press.is(WindowHover.Kind.SUB_WINDOW_STRIP), x, y);
                }
                return;
            case SUB_WINDOW_RESIZE:
                if (button == 0) {
                    this.subWindows.armResize(press.subWindow, press.subEdge,
                            x, y);
                }
                return;
            default:
                if (press.subWindow.content.pressed(press,
                        x - press.subWindow.fractionX,
                        y - press.subWindow.fractionY, button)) {
                    if (button == 0) {
                        this.pressedSubWindow = press.subWindow;
                    }
                    return;
                }
                for (ScreenPart part : this.parts) {
                    if (part.pressSubWindow(press, x, y, button)) {
                        return;
                    }
                }
        }
    }

    public void cycleWindowsAt(double x, double y) {
        WindowFrame front = WindowFrame.drawnAt(x, y);
        WindowFrame under = cycleTargetAt(x, y);
        Window behind = under == null ? null
                : WindowLayout.window(under.windowId);
        if (front == null || behind == null) {
            return;
        }
        WindowLayout.lower(front.windowId);
        selectWindow(behind);
    }

    public static WindowFrame cycleTargetAt(double x, double y) {
        List<WindowFrame> frames = WindowFrame.drawnFrames();
        WindowFrame front = null;
        for (int index = frames.size() - 1; index >= 0; index--) {
            WindowFrame frame = frames.get(index);
            if (!frame.contains(x, y)) {
                continue;
            }
            if (front != null) {
                return WindowLayout.window(frame.windowId) == null
                        ? null : frame;
            }
            if (y < frame.historyTop() || y >= frame.barTop()) {
                return null;
            }
            front = frame;
        }
        return null;
    }

    private void closeTabFrom(WindowHover press) {
        if (press.tabHit != null && press.tabHit.tab != null
                && !heldByLock(press.window)) {
            if (press.frame != null) {
                press.frame.tabBar.holdWidthsForClose();
            }
            closeTab(press.tabHit.tab);
        }
    }

    private void handleRowRightClick(WindowHover press, int mouseX) {
        Window window = press.window;
        TabRow.Row row = press.row;
        if (window == null || row == null) {
            return;
        }
        SubWindowAnchor anchor = SubWindowAnchor.onRow(press.frame, row,
                mouseX, this.width, this.height);
        selectWindow(window);
        if (press.tabHit != null && press.tabHit.tab != null) {
            this.tabMenus.showTabMenu(press.tabHit.tab, anchor, false);
        } else {
            this.tabMenus.showWindowMenu(window, anchor, false);
        }
    }

    private void handleRowClick(WindowHover press, int mouseX, int mouseY) {
        Window window = press.window;
        WindowFrame frame = press.frame;
        TabRow.Row row = press.row;
        TabRow.Hit hit = press.tabHit;
        if (window == null || frame == null || row == null) {
            return;
        }
        if (hit == null) {
            TabSelection.clear();
            selectWindow(window);
            if (window.isLocked()) {
                this.gestures.armLockedDrag(window, mouseX, mouseY);
            } else {
                pressStrip(window, frame, mouseX, mouseY);
            }
            return;
        }
        selectWindow(window);
        switch (hit.kind) {
            case TAB: {
                if (isShiftKeyDown()) {
                    TabSelection.toggle(window.getId(),
                            WindowFrame.activeTab(window, row.tabs), hit.tab);
                    return;
                }
                List<WindowPage> group = WindowGestures.draggedGroup(window,
                        hit.tab);
                boolean kept = group.size() > 1;
                boolean wholeWindow = group.size() >= window.getTabs().size();
                if (!kept) {
                    TabSelection.selectOnly(window.getId(), hit.tab);
                }
                selectTab(hit.tab);
                if (hit.tab instanceof OtherPage) {
                    focusPage((OtherPage)hit.tab);
                }
                if (window.isLocked()) {
                    this.gestures.armLockedDrag(window, mouseX, mouseY);
                    if (kept) {
                        TabSelection.selectOnly(window.getId(), hit.tab);
                    }
                } else {
                    this.gestures.armTabDrag(window, frame, row, hit.tab,
                            group, mouseX, mouseY, kept, wholeWindow);
                }
                return;
            }
            case CLOSE:
                if (heldByLock(window)) {
                    return;
                }
                frame.tabBar.holdWidthsForClose();
                closeTab(hit.tab);
                return;
            case OPTIONS:
                this.tabMenus.showTabMenu(hit.tab, SubWindowAnchor.onRow(
                        frame, row, mouseX, this.width, this.height), true);
                return;
            case DRAFT:
                TabSelection.selectOnly(window.getId(), hit.tab);
                selectTab(hit.tab);
                this.inputField.setCursorPositionEnd();
                this.inputField.setSelectionPos(0);
                return;
            case LOCK:
                WindowLayout.setLocked(window.getId(), !window.isLocked());
                return;
            case NEW_PAGE:
                openNewPage(window);
                return;
            case VIEWS:
                toggleViews(SubWindowAnchor.onRow(frame, row, mouseX,
                        this.width, this.height));
                return;
            case SEARCH:
                this.tabMenus.toggleSearch(window, SubWindowAnchor.onRow(
                        frame, row, mouseX, this.width, this.height));
                syncTypingFocus();
                return;
            case WINDOW_MENU:
                this.tabMenus.showWindowMenu(window, SubWindowAnchor.onRow(
                        frame, row, mouseX, this.width, this.height), true);
                return;
            case WINDOW_FULLSCREEN:
                if (!heldByLock(window)) {
                    WindowLayout.takeFill(window, window.isFullscreen()
                            ? Window.ScreenFill.NONE
                            : Window.ScreenFill.FULL);
                }
                return;
            case WINDOW_CLOSE:
                closeWindow(window);
                return;
            case GRIP:
                if (window.isLocked()) {
                    this.gestures.armLockedDrag(window, mouseX, mouseY);
                } else {
                    pressStrip(window, frame, mouseX, mouseY);
                }
                return;
            default:
                return;
        }
    }

    private boolean pressEdge(Window window, WindowGestures.ResizeTarget target,
                              int mouseX, int mouseY) {
        long now = System.nanoTime();
        boolean vertical = target.edge == WindowGestures.ResizeEdge.TOP
                || target.edge == WindowGestures.ResizeEdge.BOTTOM;
        boolean second = vertical
                && window.getFill() == Window.ScreenFill.NONE
                && window.getId().equals(this.edgePressWindowId)
                && this.edgePressNumber == this.pressCount - 1
                && now - this.edgePressNanos <= DOUBLE_CLICK_NANOS
                && Math.abs(mouseX - this.edgePressX)
                        <= WindowGestures.DRAG_THRESHOLD
                && Math.abs(mouseY - this.edgePressY)
                        <= WindowGestures.DRAG_THRESHOLD;
        if (second) {
            this.edgePressWindowId = null;
            WindowPlacement.Box box = WindowPlacement.restingBounds(window,
                    this.mc, this.width, this.height);
            WindowLayout.takeFill(window, WindowPlacement.columnFill(box.x,
                    box.right(), this.width));
            return true;
        }
        this.edgePressWindowId = vertical ? window.getId() : null;
        this.edgePressNumber = this.pressCount;
        this.edgePressNanos = now;
        this.edgePressX = mouseX;
        this.edgePressY = mouseY;
        return false;
    }

    private void pressDivider(WindowHover press) {
        WindowSplit split = press.frame.split;
        LostTalesUiHitBox divider = WindowDrawing.dividerBox(press.frame);
        if (split == null || divider == null) {
            return;
        }
        long now = System.nanoTime();
        double x = pointerX();
        double y = pointerY();
        boolean second = press.frame.windowId.equals(this.dividerPressWindowId)
                && this.dividerPressNumber == this.pressCount - 1
                && now - this.dividerPressNanos <= DOUBLE_CLICK_NANOS
                && Math.abs(x - this.dividerPressX)
                        <= WindowGestures.DRAG_THRESHOLD
                && Math.abs(y - this.dividerPressY)
                        <= WindowGestures.DRAG_THRESHOLD;
        if (second) {
            this.dividerPressWindowId = null;
            WindowLayout.shareSplit(split.first(), 0.5D, true);
            return;
        }
        this.dividerPressWindowId = press.frame.windowId;
        this.dividerPressNumber = this.pressCount;
        this.dividerPressNanos = now;
        this.dividerPressX = x;
        this.dividerPressY = y;
        this.gestures.startContentDrag(new SplitDividerDrag(press.frame.windowId,
                split, split.isStacked() ? y - divider.top : x - divider.left));
    }

    private void pressSubWindowStrip(SubWindow window, boolean onStrip,
                                     double x, double y) {
        long now = System.nanoTime();
        boolean second = onStrip && window == this.subStripPressWindow
                && this.subStripPressNumber == this.pressCount - 1
                && now - this.subStripPressNanos <= DOUBLE_CLICK_NANOS
                && Math.abs(x - this.subStripPressX)
                        <= WindowGestures.DRAG_THRESHOLD
                && Math.abs(y - this.subStripPressY)
                        <= WindowGestures.DRAG_THRESHOLD;
        if (second) {
            this.subStripPressWindow = null;
            this.subWindows.focus(window);
            this.subWindows.putBack(window);
            return;
        }
        this.subStripPressWindow = onStrip ? window : null;
        this.subStripPressNumber = this.pressCount;
        this.subStripPressNanos = now;
        this.subStripPressX = x;
        this.subStripPressY = y;
        this.subWindows.armMove(window, x, y);
    }

    private void pressStrip(Window window, WindowFrame frame, int mouseX,
                            int mouseY) {
        long now = System.nanoTime();
        boolean second = window.getId().equals(this.stripPressWindowId)
                && this.stripPressNumber == this.pressCount - 1
                && now - this.stripPressNanos <= DOUBLE_CLICK_NANOS
                && Math.abs(mouseX - this.stripPressX)
                        <= WindowGestures.DRAG_THRESHOLD
                && Math.abs(mouseY - this.stripPressY)
                        <= WindowGestures.DRAG_THRESHOLD;
        if (second) {
            this.stripPressWindowId = null;
            WindowLayout.takeFill(window, window.isFullscreen()
                    ? Window.ScreenFill.NONE : Window.ScreenFill.FULL);
            return;
        }
        this.stripPressWindowId = window.getId();
        this.stripPressNumber = this.pressCount;
        this.stripPressNanos = now;
        this.stripPressX = mouseX;
        this.stripPressY = mouseY;
        this.gestures.armWindowDrag(frame, mouseX, mouseY);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY,
                                  int clickedMouseButton,
                                  long timeSinceLastClick) {
        if (clickedMouseButton == 0 && this.subWindows.isHolding()) {
            this.subWindows.drag(pointerX(), pointerY());
            return;
        }
        if (clickedMouseButton == 0 && this.pressedSubWindow != null) {
            if (this.pressedSubWindow.isOpen()) {
                this.pressedSubWindow.content.dragged(
                        pointerX() - this.pressedSubWindow.fractionX,
                        pointerY() - this.pressedSubWindow.fractionY);
            }
            return;
        }
        if (clickedMouseButton == 0
                && this.gestures.onDragMove(mouseX, mouseY)) {
            return;
        }
        if (this.pressedPage != null
                && clickedMouseButton == this.pressedPageButton) {
            double[] at = onPressedPage(pointerX(), pointerY());
            if (at != null) {
                this.pressedPage.content().mouseDragged(this.mc, boxOf(at),
                        at[0], at[1], clickedMouseButton);
            }
            return;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton,
                timeSinceLastClick);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0 && this.subWindows.isHolding()) {
            this.subWindows.release();
        } else if (mouseButton == 0) {
            this.gestures.onRelease();
        }
        if (mouseButton == 0 && this.pressedSubWindow != null) {
            SubWindow released = this.pressedSubWindow;
            this.pressedSubWindow = null;
            released.content.released();
        }
        if (this.pressedPage != null && mouseButton == this.pressedPageButton) {
            OtherPage released = this.pressedPage;
            double[] at = onPressedPage(pointerX(), pointerY());
            this.pressedPage = null;
            if (at != null) {
                released.content().mouseReleased(this.mc, boxOf(at), at[0],
                        at[1], mouseButton);
            }
        }
        super.mouseMovedOrUp(mouseX, mouseY, mouseButton);
    }

    @Override
    public void func_146406_a(String[] serverCompletions) {
        for (ScreenPart part : this.parts) {
            if (part.serverCompletions(serverCompletions)) {
                return;
            }
        }
    }

    @Override
    public void func_146403_a(String text) {
        for (ScreenPart part : this.parts) {
            if (part.send(text)) {
                return;
            }
        }
        super.func_146403_a(text);
    }

    @Override
    public void confirmClicked(boolean result, int id) {
        for (ScreenPart part : this.parts) {
            if (part.confirmClicked(result, id)) {
                return;
            }
        }
        super.confirmClicked(result, id);
    }
}
