package com.ninuna.losttales.config.client;

import com.ninuna.losttales.client.window.PageKeys;
import com.ninuna.losttales.client.chat.ClientChatChannelState;
import com.ninuna.losttales.client.window.BarItem;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.PageAnswer;
import com.ninuna.losttales.client.window.PageContent;
import com.ninuna.losttales.client.window.PageRows;
import com.ninuna.losttales.client.window.OtherPage;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.client.window.SubWindowAnchor;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowBar;
import com.ninuna.losttales.client.window.WindowFrame;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowMenus;
import com.ninuna.losttales.client.window.WindowPages;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.config.server.ServerConfigApplyResult;
import com.ninuna.losttales.config.server.ServerConfigChange;
import com.ninuna.losttales.config.server.ServerConfigEntry;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesServerConfigApplyPacket;
import com.ninuna.losttales.network.packet.LostTalesServerConfigRequestPacket;
import com.ninuna.losttales.util.LostTalesWords;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

public final class ServerSettingsPage extends PageContent {
    public static final String PAGE_ID = "server_settings";

    public static final ItemStack ICON = new ItemStack(Blocks.command_block);
    private static final int MAX_SENT_BYTES = 32000;

    private static final String LANG = "gui.losttales.server_settings.";
    private static final String SAVE = "save";
    private static final String DISCARD = "discard";
    private static final String REFRESH = "refresh";
    private static final int SAVE_KEY = Keyboard.KEY_S;
    private static final int REFRESH_KEY = Keyboard.KEY_R;
    private static final int ANSWER_TICKS = 200;

    private enum Wait { NONE, SETTINGS, RESULT }

    private final ServerSettingsDraft draft = new ServerSettingsDraft();
    private final ServerSettingsRows rows;
    private final PageRows list;
    private int generation;
    private Wait awaiting = Wait.NONE;
    private int expected;
    private int waitedTicks;
    private List<ServerConfigChange> sent;
    private String query = "";

    public ServerSettingsPage() {
        this.rows = new ServerSettingsRows(new ServerSettingsRows.Host() {
            @Override
            public ServerSettingsDraft draft() {
                return ServerSettingsPage.this.draft;
            }

            @Override
            public int generation() {
                return ServerSettingsPage.this.generation;
            }

            @Override
            public boolean stands(int generation) {
                OtherPage tab = tab();
                return generation == ServerSettingsPage.this.generation
                        && tab != null && WindowLayout.isOpen(tab);
            }
        });
        this.list = new PageRows(new PageRows.Taker() {
            @Override
            public void take(MenuWindow.Entry entry, String part,
                             boolean back, LostTalesUiHitBox row) {
                ServerSettingsPage.this.take(entry, part, back, row);
            }
        });
    }

    private static String word(String key) {
        return StatCollector.translateToLocal(LANG + key);
    }

    private static String word(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(LANG + key, args);
    }

    @Override
    public void shown() {
        if (WindowScreen.current() != null) {
            read();
        }
    }

    @Override
    public void hidden() {
        OtherPage tab = tab();
        if (tab == null || !WindowLayout.isOpen(tab)) {
            forget();
        }
    }

    private void forget() {
        this.draft.clear();
        this.generation++;
        this.awaiting = Wait.NONE;
        this.sent = null;
        clearAnswer();
    }

    private void read() {
        if (this.awaiting != Wait.NONE) {
            return;
        }
        this.expected = ClientServerConfigCache.getSnapshotSequence() + 1;
        this.awaiting = Wait.SETTINGS;
        this.waitedTicks = 0;
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesServerConfigRequestPacket());
        sayWorking(word("loading"));
    }

    private void load(List<ServerConfigEntry> snapshot) {
        this.draft.load(snapshot);
        this.generation++;
    }

    private static int sizeOf(LostTalesServerConfigApplyPacket packet) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            packet.toBytes(buffer);
            return buffer.readableBytes();
        } finally {
            buffer.release();
        }
    }

    private void save() {
        List<ServerConfigChange> changes = this.draft.changes();
        if (changes.isEmpty() || this.awaiting != Wait.NONE) {
            return;
        }
        this.sent = changes;
        LostTalesServerConfigApplyPacket packet =
                new LostTalesServerConfigApplyPacket(changes);
        if (sizeOf(packet) > MAX_SENT_BYTES) {
            sayRefused(word("too_much"));
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(packet);
        this.expected = ClientServerConfigCache.getResultSequence() + 1;
        this.awaiting = Wait.RESULT;
        this.waitedTicks = 0;
        sayWorking(word("applying"));
    }

    private void refresh() {
        if (this.awaiting != Wait.NONE) {
            return;
        }
        if (this.draft.count() == 0) {
            read();
            return;
        }
        WindowScreen screen = WindowScreen.current();
        OtherPage tab = tab();
        if (screen != null && tab != null) {
            screen.ask(tab, word("discard.title"), word("discard.question"),
                    word("discard.confirm"), new Runnable() {
                        @Override
                        public void run() {
                            ServerSettingsPage.this.draft.discard();
                            read();
                        }
                    });
        }
    }

    @Override
    public void tick() {
        if (this.awaiting == Wait.SETTINGS
                && ClientServerConfigCache.getSnapshotSequence() >= this.expected) {
            this.awaiting = Wait.NONE;
            load(ClientServerConfigCache.getSnapshot());
            if (lastAnswer().kind() == PageAnswer.Kind.WORKING) {
                clearAnswer();
            }
        } else if (this.awaiting == Wait.RESULT
                && ClientServerConfigCache.getResultSequence() >= this.expected) {
            this.awaiting = Wait.NONE;
            answer(ClientServerConfigCache.getResult());
        } else if (this.awaiting != Wait.NONE && ++this.waitedTicks >= ANSWER_TICKS) {
            this.awaiting = Wait.NONE;
            this.sent = null;
            sayRefused(word("no_answer"));
        }
    }

    private void answer(ServerConfigApplyResult result) {
        List<ServerConfigChange> changes = this.sent;
        this.sent = null;
        if (result == null) {
            sayRefused(word("no_answer"));
            return;
        }
        this.draft.settle(changes, result);
        List<ServerConfigApplyResult.Refusal> refused = result.getRefused();
        if (result.getMessage().length() > 0) {
            sayRefused(LostTalesWords.LANG.format(result.getMessage()));
        } else if (!refused.isEmpty()) {
            ServerConfigApplyResult.Refusal first = refused.get(0);
            String name = settingName(first.getName());
            String reason = first.reason(LostTalesWords.LANG);
            sayRefused(refused.size() == 1
                    ? word("refused", name, reason)
                    : word("refused.more", name, reason,
                            Integer.valueOf(refused.size() - 1)));
        } else if (result.getApplied().isEmpty()) {
            sayDone(word("nothing_changed"));
        } else {
            String waiting = settingNames(result.getWaiting());
            if (result.getRestarted().isEmpty()) {
                sayDone(waiting.length() == 0 ? word("saved")
                        : word("saved.next_start", waiting));
            } else {
                String restarted = result.restartedIn(LostTalesWords.LANG);
                sayDone(waiting.length() == 0 ? word("saved.restarted", restarted)
                        : word("saved.restarted.next_start", restarted, waiting));
            }
        }
    }

    private static String settingNames(List<String> qualifiedNames) {
        StringBuilder joined = new StringBuilder();
        for (String name : qualifiedNames) {
            if (joined.length() > 0) {
                joined.append(", ");
            }
            joined.append(settingName(name));
        }
        return joined.toString();
    }

    private static String settingName(String qualifiedName) {
        int point = qualifiedName.indexOf('.');
        return point < 0 ? ServerSettingNames.name(qualifiedName)
                : ServerSettingsRows.settingName(qualifiedName.substring(0, point),
                        qualifiedName.substring(point + 1));
    }

    private void take(MenuWindow.Entry entry, String part, boolean back,
                      LostTalesUiHitBox row) {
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
        ServerConfigEntry setting = this.rows.entryFor(entry.id);
        if (setting == null) {
            return;
        }
        if (setting.getType() == ServerConfigEntry.Type.BOOLEAN) {
            this.draft.set(setting, String.valueOf(
                    !ServerSettingsRows.isOn(this.draft.value(setting))));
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

    @Override
    public void draw(Minecraft minecraft, LostTalesUiHitBox box, double clipX,
                     double clipY, double pointerX, double pointerY,
                     float partialTicks, int alpha) {
        List<MenuWindow.Entry> built = this.rows.build(this.query);
        if (built.isEmpty() && this.draft.isLoaded()) {
            built.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                    "gui.losttales.window.settings.none")));
        }
        this.list.setRows(built);
        LostTalesUiHitBox rowsBox = PageRows.column(box);
        this.list.draw(minecraft, rowsBox, clipX + (rowsBox.left - box.left),
                clipY + (rowsBox.top - box.top), pointerX, pointerY, alpha);
    }


    @Override
    public boolean acts(LostTalesUiHitBox box, double x, double y) {
        return this.draft.isLoaded() && this.list.acts(PageRows.column(box), x, y);
    }

    @Override
    public String tipAt(LostTalesUiHitBox box, double x, double y) {
        return this.draft.isLoaded() ? this.list.tipAt(PageRows.column(box), x, y) : "";
    }

    @Override
    public boolean mousePressed(Minecraft minecraft, LostTalesUiHitBox box,
                                double x, double y, int button) {
        return this.draft.isLoaded()
                && this.list.press(PageRows.column(box), x, y, button);
    }

    @Override
    public boolean scroll(LostTalesUiHitBox box, double x, double y,
                          int lines) {
        if (!this.draft.isLoaded() || lines == 0
                || !PageRows.column(box).contains(x, y)) {
            return false;
        }
        this.list.scroll(lines);
        return true;
    }

    @Override
    public int tone() {
        return LostTalesColors.rgb(LostTalesColors.CONSOLE_TONE);
    }

    @Override
    public boolean isAvailable() {
        return ClientChatChannelState.canEditServerConfig();
    }

    @Override
    public List<PageKeys.Area> keyAreas() {
        return PageKeys.pageArea("gui.losttales.page.server_settings",
                PageKeys.pageKey(PAGE_ID, "save", Keyboard.KEY_S),
                PageKeys.pageKey(PAGE_ID, "refresh", Keyboard.KEY_R),
                PageKeys.pageKey(PAGE_ID, "step", PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "back", PageKeys.RIGHT_CLICK),
                PageKeys.pageKey(PAGE_ID, "ten",
                        Keyboard.KEY_LSHIFT, PageKeys.PLUS, PageKeys.CLICK),
                PageKeys.pageKey(PAGE_ID, "type", PageKeys.CLICK),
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
        return this.query.length() == 0 || !this.draft.isLoaded() ? -1
                : PageRows.found(this.rows.build(this.query));
    }

    @Override
    public List<BarItem> barItems() {
        List<BarItem> items = new ArrayList<BarItem>(4);
        int waiting = this.draft.count();
        items.add(orWhy(BarItem.button(SAVE, word("save"),
                new ItemStack(Items.paper)).lit(waiting > 0)
                .tip(WindowBar.withKey(word("save.tip"), SAVE_KEY)),
                whyNoSave()));
        items.add(orWhy(BarItem.button(DISCARD, word("discard"),
                LostTalesUiSheet.REPLY, LostTalesUiSheet.REPLY_HOVER)
                .tip(word("discard.tip")), waiting > 0 ? ""
                        : word("why.nothing_waits")));
        items.add(orWhy(BarItem.button(REFRESH, word("refresh"),
                new ItemStack(Items.clock)).tip(WindowBar.withKey(
                        word("refresh.tip"), REFRESH_KEY)), whyNoRefresh()));
        if (waiting > 0) {
            items.add(BarItem.words(waiting == 1 ? word("waiting.one")
                    : word("waiting.many", Integer.valueOf(waiting))));
        }
        return items;
    }

    private String whyNoSave() {
        return this.awaiting != Wait.NONE ? word("why.waiting")
                : this.draft.count() == 0 ? word("why.nothing_waits") : "";
    }

    private String whyNoRefresh() {
        return this.awaiting != Wait.NONE ? word("why.waiting") : "";
    }

    private static BarItem orWhy(BarItem item, String why) {
        return why == null || why.length() == 0 ? item : item.unavailable(why);
    }

    @Override
    public void barPressed(String id, int offer) {
        if (SAVE.equals(id)) {
            save();
        } else if (DISCARD.equals(id)) {
            this.draft.discard();
        } else if (REFRESH.equals(id)) {
            refresh();
        }
    }

    @Override
    public boolean keyTyped(char typedChar, int keyCode) {
        if (keyCode == SAVE_KEY) {
            if (whyNoSave().length() == 0) {
                save();
            }
            return true;
        }
        if (keyCode == REFRESH_KEY) {
            if (whyNoRefresh().length() == 0) {
                refresh();
            }
            return true;
        }
        return false;
    }
}
