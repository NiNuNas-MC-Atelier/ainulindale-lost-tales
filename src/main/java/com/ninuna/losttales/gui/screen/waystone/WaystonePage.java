package com.ninuna.losttales.gui.screen.waystone;

import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.block.ELostTalesBlock;
import com.ninuna.losttales.block.custom.LostTalesBlockWaystone;
import com.ninuna.losttales.block.tileentity.LostTalesTileEntityWaystone;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.fellowship.ClientFellowshipStateCache;
import com.ninuna.losttales.client.mapmarker.LostTalesClientWaystoneTravelContext;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapGui;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapMarkerIconOverlay;
import com.ninuna.losttales.client.mapmarker.LostTalesLotrWaypointText;
import com.ninuna.losttales.client.mapmarker.LostTalesMapPage;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.PageRows;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.client.window.SubWindowAnchor;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowFrame;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowMenus;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WorldPageReach;
import com.ninuna.losttales.client.window.WorldPageWatch;
import com.ninuna.losttales.fellowship.sync.FellowshipSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipStateSnapshot;
import com.ninuna.losttales.gui.hud.compass.marker.LostTalesCompassMarker;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerEditableSettings;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerIdResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNamedAfter;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNames;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerSource;
import com.ninuna.losttales.mapmarker.LostTalesWaystoneSettingsService;
import com.ninuna.losttales.mapmarker.LostTalesWaystoneStateReason;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesWaystoneSettingsRequestPacket;
import com.ninuna.losttales.network.packet.LostTalesWaystoneStatePacket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lotr.common.LOTRDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;

public final class WaystonePage extends PageContent
        implements WorldPageWatch.Watched {
    public static final String PAGE_ID = "waystone";

    public static final ItemStack ICON = new ItemStack(Items.compass);

    private static final String DESTINATIONS = "destinations";
    private static final String SAVE = "save";
    private static final int DESTINATIONS_KEY = Keyboard.KEY_D;
    private static final int SAVE_KEY = Keyboard.KEY_S;
    private static final String SERVER_LINES = "chat.losttales.waystone.";
    private static final int ANSWER_TICKS = 100;
    private static final int MAX_OFFERS = 8;

    private final Minecraft mc = Minecraft.getMinecraft();
    private WaystoneRows rows;
    private int shownCount;
    private final PageRows list;
    private LostTalesWaystoneStatePacket state;
    private WaystoneDraft draft;
    private String lore = "";
    private boolean shareWithFellowship;
    private String shareTarget = "";
    private boolean waiting;
    private int waitedTicks;
    private LostTalesMapMarkerEditableSettings sent;
    private LostTalesWaystoneStatePacket asking;
    private String query = "";

    public WaystonePage() {
        this.rows = newRows();
        this.list = new PageRows(new PageRows.Taker() {
            @Override
            public void take(MenuWindow.Entry entry, String part,
                             boolean back, LostTalesUiHitBox row) {
                WaystonePage.this.take(entry, part, back, row);
            }
        });
    }

    public static void accept(LostTalesWaystoneStatePacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        WindowPages.Page page = WindowPages.byId(PAGE_ID);
        PageContent content = page == null ? null : page.content();
        if (!(content instanceof WaystonePage)) {
            return;
        }
        WaystonePage waystone = (WaystonePage)content;
        if (packet.isOpening()) {
            waystone.open(packet);
            WindowScreen.openPage(PAGE_ID);
        } else {
            waystone.answer(packet);
        }
    }

    private static String word(String key) {
        return StatCollector.translateToLocal("gui.losttales.waystone." + key);
    }

    private static String word(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.waystone." + key, args);
    }

    private void open(LostTalesWaystoneStatePacket packet) {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        boolean tabOpen = tab != null && WindowLayout.isOpen(tab);
        if (tabOpen && isShown(packet)) {
            this.draft.rebase(this.state.getSettings(), packet.getSettings());
            this.state = packet;
            this.lore = loreOf(packet);
            return;
        }
        if (tabOpen && this.draft != null && this.draft.isChanged()) {
            this.asking = packet;
            return;
        }
        turnTo(packet);
    }

    private void turnTo(LostTalesWaystoneStatePacket packet) {
        forget();
        this.state = packet;
        this.draft = new WaystoneDraft(packet.getSettings());
        this.lore = loreOf(packet);
        this.list.toTop();
    }

    private void askToDiscard() {
        WindowScreen screen = WindowScreen.current();
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (this.asking == null || screen == null || tab == null
                || this.state == null) {
            return;
        }
        final LostTalesWaystoneStatePacket next = this.asking;
        if (screen.ask(tab, word("discard.title"),
                word("discard", shownName(this.state)),
                word("discard.confirm"), new Runnable() {
                    @Override
                    public void run() {
                        turnTo(next);
                    }
                })) {
            this.asking = null;
        }
    }

    // A stale revision brings back the current state instead of every change. Otherwise the
    // player's changes since the request stay on top of the newer state.
    private void answer(LostTalesWaystoneStatePacket packet) {
        if (!isShown(packet)) {
            return;
        }
        LostTalesWaystoneStateReason reason = packet.getReason();
        if (reason == LostTalesWaystoneStateReason.STALE) {
            this.draft.reset(packet.getSettings());
        } else {
            this.draft.rebase(reason == LostTalesWaystoneStateReason.SAVED
                    && this.sent != null ? this.sent
                    : this.state.getSettings(), packet.getSettings());
        }
        this.state = packet;
        this.lore = loreOf(packet);
        this.waiting = false;
        this.sent = null;
        if (reason == LostTalesWaystoneStateReason.DESTINATIONS) {
            openMap();
            return;
        }
        String words = StatCollector.translateToLocal(reason.getMessageKey());
        if (reason.isRefusal()) {
            sayRefused(words);
        } else {
            sayDone(words);
        }
    }

    @Override
    public boolean answersLine(String key) {
        return key.startsWith(SERVER_LINES);
    }

    // When the server says the player can't see the waystone any more, the tab closes, since the
    // server refuses every press from then on.
    @Override
    public void answerLine(String key, String words) {
        boolean asked = this.waiting;
        this.waiting = false;
        if (LostTalesWaystoneSettingsService.OUT_OF_SIGHT_LINE.equals(key)
                || asked && LostTalesWaystoneSettingsService.PRIVATE_LINE
                        .equals(key)) {
            OtherPage tab = WindowPages.tab(PAGE_ID);
            if (tab != null && WindowLayout.isOpen(tab)) {
                WorldPageWatch.close(tab, words);
            }
            forget();
            return;
        }
        if (LostTalesWaystoneStateReason.SAVED.getMessageKey().equals(key)) {
            sayDone(words);
        } else {
            this.sent = null;
            sayRefused(words);
        }
    }

    private boolean isShown(LostTalesWaystoneStatePacket packet) {
        return this.state != null && this.draft != null
                && packet.getDimensionId() == this.state.getDimensionId()
                && packet.getX() == this.state.getX()
                && packet.getY() == this.state.getY()
                && packet.getZ() == this.state.getZ()
                && packet.getMarkerId().equals(this.state.getMarkerId());
    }

    private void forget() {
        this.shownCount++;
        this.rows = newRows();
        this.state = null;
        this.draft = null;
        this.lore = "";
        this.waiting = false;
        this.sent = null;
        this.shareWithFellowship = false;
        this.shareTarget = "";
        this.asking = null;
        clearAnswer();
    }

    private WaystoneRows newRows() {
        return new WaystoneRows(new Host(this.shownCount),
                LostTalesLotrMapMarkerIconOverlay.EDITOR_ICON_SIZE);
    }

    private String loreOf(LostTalesWaystoneStatePacket packet) {
        return LostTalesLotrWaypointText.resolveDescription("",
                LostTalesMapMarkerIdResolver.resolveLotrWaypointId(
                        packet.getMarkerId()), this.mc.thePlayer);
    }

    @Override
    public void tick() {
        watch();
        if (this.waiting && ++this.waitedTicks >= ANSWER_TICKS) {
            this.waiting = false;
            this.sent = null;
            sayRefused(word("no_answer"));
        }
        askToDiscard();
    }

    @Override
    public void watch() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (tab == null || !WindowLayout.isOpen(tab)) {
            return;
        }
        WorldPageReach.Leave leave = leave();
        if (leave != null) {
            close(tab, leave);
        }
    }

    private WorldPageReach.Leave leave() {
        EntityPlayer player = this.mc.thePlayer;
        World world = this.mc.theWorld;
        if (this.state == null || player == null || world == null) {
            return WorldPageReach.Leave.GONE;
        }
        int x = this.state.getX();
        int y = this.state.getY();
        int z = this.state.getZ();
        boolean standing = world.provider != null
                && world.provider.dimensionId == this.state.getDimensionId()
                && world.getBlock(x, y, z) == ELostTalesBlock.WAYSTONE.getBlock()
                && world.getBlockMetadata(x, y, z)
                        != LostTalesBlockWaystone.UPPER_METADATA;
        return WorldPageReach.check(player.dimension, player.posX,
                player.boundingBox.minY, player.posZ,
                this.state.getDimensionId(), x, y, z, standing,
                LostTalesTileEntityWaystone.REACH_SQ);
    }

    private static String shownName(LostTalesWaystoneStatePacket state) {
        if (state.getName().trim().length() == 0) {
            String called = LostTalesMapMarkerNamedAfter.shownName(
                    state.getNamedAfter());
            if (called.length() > 0) {
                return called;
            }
        }
        return LostTalesMapMarkerNames.shownName(state.getMarkerId(),
                state.getName());
    }

    private void close(OtherPage tab, WorldPageReach.Leave leave) {
        String name = this.state == null ? StatCollector.translateToLocal(
                "gui.losttales.page.waystone") : shownName(this.state);
        WorldPageWatch.close(tab, StatCollector.translateToLocalFormatted(
                leave.messageKey("waystone"), name));
        forget();
    }

    @Override
    public void hidden() {
        OtherPage tab = WindowPages.tab(PAGE_ID);
        if (tab == null || !WindowLayout.isOpen(tab)) {
            forget();
        }
    }

    private void take(MenuWindow.Entry entry, String part, boolean back,
                      LostTalesUiHitBox row) {
        if (this.state == null || this.draft == null) {
            return;
        }
        Settings.Setting typed = this.rows.typedFor(entry.id);
        if (typed instanceof Settings.Numeric) {
            Settings.Numeric number = (Settings.Numeric)typed;
            if (MenuWindow.PART_VALUE.equals(part) && !back) {
                openValue(number, row);
            } else {
                boolean up = MenuWindow.PART_MORE.equals(part)
                        || !MenuWindow.PART_LESS.equals(part) && !back;
                number.move(up, GuiScreen.isShiftKeyDown());
            }
            return;
        }
        if (typed != null) {
            if (!back) {
                openValue(typed, row);
            }
            return;
        }
        String id = entry.id;
        if (WaystoneRows.DISCOVERABLE.equals(id)) {
            this.draft.setDiscoverable(!this.draft.isDiscoverable());
        } else if (WaystoneRows.HIDDEN.equals(id)) {
            this.draft.setHidden(!this.draft.isHidden());
        } else if (WaystoneRows.REGION.equals(id)) {
            this.draft.setRequiresRegion(!this.draft.requiresRegion());
        } else if (WaystoneRows.FAST_TRAVEL.equals(id)) {
            this.draft.setFastTravel(!this.draft.hasFastTravel());
        } else if (WaystoneRows.SHARE.equals(id) && !back) {
            share(false);
        } else if (WaystoneRows.UNSHARE.equals(id) && !back) {
            share(true);
        } else if (WaystoneRows.HAND_OVER.equals(id) && !back) {
            handOver();
        }
    }

    private void openValue(Settings.Setting setting, LostTalesUiHitBox row) {
        WindowScreen screen = WindowScreen.current();
        OtherPage tab = WindowPages.tab(PAGE_ID);
        Window window = tab == null ? null : WindowLayout.windowOf(tab);
        if (screen == null || window == null || row == null) {
            return;
        }
        SubWindowAnchor anchor = SubWindowAnchor.inward(
                (int)Math.floor(row.left), (int)Math.floor(row.top),
                (int)Math.ceil(row.right()), (int)Math.ceil(row.bottom()),
                WindowFrame.find(window.getId()), screen.width,
                screen.height);
        screen.settings().openValue(setting,
                WindowMenus.hangingFrom(anchor));
        screen.leavePage();
        screen.syncTypingFocus();
    }

    private void save() {
        if (this.state == null || this.draft == null || this.waiting
                || !this.state.canEdit() || !this.draft.isChanged()) {
            return;
        }
        LostTalesMapMarkerEditableSettings settings;
        LostTalesWaystoneSettingsRequestPacket packet;
        try {
            settings = this.draft.toSettings();
            packet = LostTalesWaystoneSettingsRequestPacket.save(
                    this.state.getX(), this.state.getY(), this.state.getZ(),
                    this.state.getMarkerId(), this.state.getRevision(),
                    settings);
        } catch (IllegalArgumentException invalid) {
            sayRefused(word("invalid_settings"));
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(packet);
        this.sent = settings;
        beginWaiting();
    }

    private void share(boolean remove) {
        String name = this.shareTarget.trim();
        if (this.state == null || this.waiting || !this.state.canEdit()
                || name.length() == 0) {
            return;
        }
        LostTalesWaystoneSettingsRequestPacket packet;
        try {
            packet = this.shareWithFellowship
                    ? LostTalesWaystoneSettingsRequestPacket.shareFellowship(
                            remove, this.state.getX(), this.state.getY(),
                            this.state.getZ(), this.state.getMarkerId(),
                            this.state.getRevision(), name)
                    : LostTalesWaystoneSettingsRequestPacket.share(
                            remove, this.state.getX(), this.state.getY(),
                            this.state.getZ(), this.state.getMarkerId(),
                            this.state.getRevision(), name);
        } catch (IllegalArgumentException invalid) {
            sayRefused(word("invalid_share_target"));
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(packet);
        this.sent = null;
        beginWaiting();
    }

    private void handOver() {
        String name = this.shareTarget.trim();
        if (this.state == null || this.waiting || !this.state.canEdit()
                || !this.state.managesMarkers() || this.shareWithFellowship
                || name.length() == 0) {
            return;
        }
        LostTalesWaystoneSettingsRequestPacket packet;
        try {
            packet = LostTalesWaystoneSettingsRequestPacket.handOver(
                    this.state.getX(), this.state.getY(), this.state.getZ(),
                    this.state.getMarkerId(), this.state.getRevision(), name);
        } catch (IllegalArgumentException invalid) {
            sayRefused(word("invalid_share_target"));
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(packet);
        this.sent = null;
        beginWaiting();
    }

    private void beginWaiting() {
        this.waiting = true;
        this.waitedTicks = 0;
        sayWorking(word("saving"));
    }

    private void travel() {
        if (this.state == null || this.waiting
                || whyNoDestinations().length() > 0) {
            return;
        }
        LostTalesWaystoneSettingsRequestPacket packet;
        try {
            packet = LostTalesWaystoneSettingsRequestPacket.destinations(
                    this.state.getX(), this.state.getY(), this.state.getZ(),
                    this.state.getMarkerId(), this.state.getRevision());
        } catch (IllegalArgumentException invalid) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(packet);
        this.sent = null;
        this.waiting = true;
        this.waitedTicks = 0;
    }

    private void openMap() {
        if (this.state == null || this.mc.thePlayer == null) {
            return;
        }
        LostTalesClientWaystoneTravelContext.begin(
                this.mc.thePlayer.dimension, this.state.getX(),
                this.state.getY(), this.state.getZ(),
                this.state.getMarkerId());
        OtherPage map = WindowPages.tab(LostTalesMapPage.PAGE_ID);
        OtherPage own = WindowPages.tab(PAGE_ID);
        Window window = own == null ? null : WindowLayout.windowOf(own);
        if (map == null || !LostTalesMapPage.standsInWindow()
                || WindowScreen.current() == null) {
            LostTalesLotrMapGui.open();
            return;
        }
        if (!WindowLayout.isOpen(map) && window != null
                && WindowLayout.addTab(window.getId(), map)) {
            WindowLayout.moveTab(map, window.getId(),
                    window.getTabs().indexOf(own) + 1);
        }
        WindowScreen.openPage(LostTalesMapPage.PAGE_ID);
    }

    private boolean inMiddleEarth() {
        return this.mc.thePlayer != null && this.mc.thePlayer.dimension
                == LOTRDimension.MIDDLE_EARTH.dimensionID;
    }

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        if (this.draft == null) {
            return;
        }
        List<MenuWindow.Entry> built = this.rows.build(this.query);
        if (built.isEmpty()) {
            built.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                    "gui.losttales.window.settings.none")));
        }
        this.list.setRows(built);
        LostTalesUiHitBox column = PageRows.column(box);
        this.list.draw(minecraft, column, clipX + (column.left - box.left),
                clipY + (column.top - box.top), pointerX, pointerY, alpha);
    }


    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        return this.draft != null && this.list.acts(PageRows.column(box), x, y);
    }

    @Override
    public String tipAt(LostTalesUiHitBox box, double x, double y) {
        return this.draft == null ? "" : this.list.tipAt(PageRows.column(box), x, y);
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        return this.draft != null
                && this.list.press(PageRows.column(box), x, y, button);
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        if (this.draft == null || lines == 0
                || !PageRows.column(box).contains(x, y)) {
            return false;
        }
        this.list.scroll(lines);
        return true;
    }

    @Override
    public int tone() {
        return this.state == null ? LostTalesUiInk.IVORY
                : markerRgb(this.state.getSettings().getColorName());
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.waystone",
                PageKeys.pageKey(PAGE_ID, "destinations", Keyboard.KEY_D),
                PageKeys.pageKey(PAGE_ID, "save", Keyboard.KEY_S),
                PageKeys.pageKey(PAGE_ID, "take", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "back", PageKeys.RIGHT_CLICK),
                PageKeys.pageKey(PAGE_ID, "wheel", PageKeys.WHEEL));
    }

    @Override
    public String searchPrompt() {
        return word("search");
    }

    @Override
    public void search(String words) {
        this.query = words == null ? "" : words.trim();
    }

    @Override
    public int found() {
        return this.query.length() == 0 || this.draft == null ? -1
                : PageRows.found(this.rows.build(this.query));
    }

    @Override
    public List<BarItem> barItems() {
        if (this.state == null || this.draft == null) {
            return Collections.emptyList();
        }
        List<BarItem> items = new ArrayList<BarItem>(2);
        items.add(orWhy(BarItem.button(DESTINATIONS, word("destinations"),
                new ItemStack(Items.map)).tip(WindowBar.withKey(
                        word("destinations.tip"), DESTINATIONS_KEY)),
                whyNoDestinations()));
        items.add(orWhy(BarItem.button(SAVE, word("save"),
                new ItemStack(Items.paper)).lit(this.draft.isChanged())
                .tip(WindowBar.withKey(word("save.tip"), SAVE_KEY)),
                whyNoSave()));
        return items;
    }

    private String whyNoDestinations() {
        return !this.state.hasFastTravel() ? word("why.no_fast_travel")
                : !inMiddleEarth() ? word("why.not_middle_earth")
                : this.waiting ? word("why.waiting") : "";
    }

    private String whyNoSave() {
        return !this.state.canEdit() ? word("read_only")
                : this.waiting ? word("why.waiting")
                : this.draft.isChanged() ? "" : word("why.nothing_changed");
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (this.state == null || this.draft == null) {
            return false;
        }
        if (keyCode == DESTINATIONS_KEY) {
            if (whyNoDestinations().length() == 0) {
                travel();
            }
            return true;
        }
        if (keyCode == SAVE_KEY) {
            if (whyNoSave().length() == 0) {
                save();
            }
            return true;
        }
        return false;
    }

    private static BarItem orWhy(BarItem item, String why) {
        return why == null || why.length() == 0 ? item : item.unavailable(why);
    }

    @Override
    public void barPressed(String id, int offer) {
        if (DESTINATIONS.equals(id)) {
            travel();
        } else if (SAVE.equals(id)) {
            save();
        }
    }

    private final class Host implements WaystoneRows.Host {
        private final int made;

        Host(int made) {
            this.made = made;
        }

        @Override
        public WaystoneDraft draft() {
            return WaystonePage.this.draft;
        }

        @Override
        public boolean canEdit() {
            return WaystonePage.this.state != null
                    && WaystonePage.this.state.canEdit();
        }

        @Override
        public boolean isWaiting() {
            return WaystonePage.this.waiting;
        }

        @Override
        public String markerId() {
            return WaystonePage.this.state == null ? ""
                    : WaystonePage.this.state.getMarkerId();
        }

        @Override
        public int sharedCharacters() {
            return WaystonePage.this.state == null ? 0
                    : WaystonePage.this.state.getSharedCharacterCount();
        }

        @Override
        public int sharedFellowships() {
            return WaystonePage.this.state == null ? 0
                    : WaystonePage.this.state.getSharedFellowshipCount();
        }

        @Override
        public boolean sharesWithFellowship() {
            return WaystonePage.this.shareWithFellowship;
        }

        @Override
        public void setSharesWithFellowship(boolean fellowship) {
            if (WaystonePage.this.shareWithFellowship != fellowship) {
                WaystonePage.this.shareWithFellowship = fellowship;
                WaystonePage.this.shareTarget = "";
            }
        }

        @Override
        public String shareTarget() {
            return WaystonePage.this.shareTarget;
        }

        @Override
        public void setShareTarget(String name) {
            WaystonePage.this.shareTarget = name == null ? "" : name.trim();
        }

        @Override
        public String nativeLore() {
            return WaystonePage.this.lore;
        }

        @Override
        public String defaultName() {
            return WaystonePage.this.state == null ? ""
                    : LostTalesMapMarkerNamedAfter.shownName(
                            WaystonePage.this.state.getNamedAfter());
        }

        @Override
        public String defaultCategory() {
            LostTalesWaystoneStatePacket state = WaystonePage.this.state;
            return state == null ? "" : LostTalesMapMarkerNames.shownCategory("",
                    state.isPlayerPlaced()
                            ? LostTalesMapMarkerSource.PLAYER_CREATED
                            : LostTalesMapMarkerSource.CUSTOM_PRESET,
                    state.hasFastTravel());
        }

        @Override
        public String defaultDescription() {
            LostTalesWaystoneStatePacket state = WaystonePage.this.state;
            if (WaystonePage.this.lore.length() > 0 || state == null) {
                return WaystonePage.this.lore;
            }
            return LostTalesMapMarkerNames.defaultDescription(
                    state.isPlayerPlaced()
                            ? LostTalesMapMarkerSource.PLAYER_CREATED
                            : LostTalesMapMarkerSource.CUSTOM_PRESET);
        }

        @Override
        public List<String> offers(String typed) {
            return names(typed);
        }

        @Override
        public String ownerName() {
            return WaystonePage.this.state == null ? ""
                    : WaystonePage.this.state.getOwnerName();
        }

        @Override
        public boolean isPlayerPlaced() {
            return WaystonePage.this.state != null
                    && WaystonePage.this.state.isPlayerPlaced();
        }

        @Override
        public boolean managesMarkers() {
            return WaystonePage.this.state != null
                    && WaystonePage.this.state.managesMarkers();
        }

        @Override
        public boolean stands() {
            OtherPage tab = WindowPages.tab(PAGE_ID);
            return this.made == WaystonePage.this.shownCount
                    && WaystonePage.this.draft != null && tab != null
                    && WindowLayout.isOpen(tab);
        }

        @Override
        public MenuWindow.Picture iconPicture() {
            final String icon = WaystonePage.this.draft.icon();
            final String color = WaystonePage.this.draft.color();
            return new MenuWindow.Picture() {
                @Override
                public void draw(Minecraft minecraft, float x,
                                 float labelTop, int alpha) {
                    float half = LostTalesLotrMapMarkerIconOverlay
                            .EDITOR_ICON_SIZE / 2.0F;
                    LostTalesLotrMapMarkerIconOverlay.renderEditorIconPreview(
                            minecraft, icon, color, x + half,
                            labelTop + LostTalesUiInk.CAP_HEIGHT / 2.0F,
                            alpha / 255.0F);
                }
            };
        }

        @Override
        public int colorRgb(String color) {
            return markerRgb(color);
        }
    }

    private static int markerRgb(String color) {
        float[] rgb = LostTalesCompassMarker.parseColor(color);
        return channel(rgb[0]) << 16 | channel(rgb[1]) << 8
                | channel(rgb[2]);
    }

    private static int channel(float share) {
        return Math.max(0, Math.min(255, Math.round(share * 255.0F)));
    }

    private List<String> names(String typed) {
        String words = typed == null ? "" : typed.trim();
        String wanted = words.toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<String>();
        for (String name : this.shareWithFellowship ? fellowshipNames()
                : characterNames()) {
            if (found.size() >= MAX_OFFERS) {
                break;
            }
            if (!name.equalsIgnoreCase(words) && (wanted.length() == 0
                    || name.toLowerCase(Locale.ROOT).contains(wanted))) {
                found.add(name);
            }
        }
        return found;
    }

    private List<String> characterNames() {
        List<String> names = new ArrayList<String>();
        EntityPlayer self = this.mc.thePlayer;
        if (self == null) {
            return names;
        }
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            String name = appearance == null || !appearance.hasCharacter()
                    || self.getUniqueID().equals(appearance.getPlayerId())
                    ? null : appearance.getCharacterName();
            if (name != null && name.trim().length() > 0) {
                names.add(name.trim());
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    private List<String> fellowshipNames() {
        List<String> names = new ArrayList<String>();
        FellowshipStateSnapshot snapshot =
                ClientFellowshipStateCache.getSnapshot();
        if (snapshot == null || !snapshot.isAvailable()) {
            return names;
        }
        for (FellowshipSnapshot fellowship : snapshot.getFellowships()) {
            if (fellowship != null && fellowship.getName() != null
                    && fellowship.getName().trim().length() > 0) {
                names.add(fellowship.getName().trim());
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }
}
