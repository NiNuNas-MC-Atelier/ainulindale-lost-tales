package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.client.window.OptionGlyph;
import com.ninuna.losttales.client.window.PageHelp;
import com.ninuna.losttales.client.window.PageCategory;
import com.ninuna.losttales.client.window.PageOption;
import com.ninuna.losttales.client.window.Settings;
import com.ninuna.losttales.client.window.TabMark;
import com.ninuna.losttales.client.window.ToolStrip;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowMenus;
import com.ninuna.losttales.client.window.WindowScreen;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

// Whispering someone as Aldric and as Beren are two different conversations. The accounts are still
// sent along, since messages are routed to them.
public final class ConversationPage extends WindowPage {
    private static final String MENU_MARK_READ = "mark_read";
    private static final String MENU_JUMP_UNREAD = "jump_unread";
    private static final String MENU_NOTIFY = "notify";
    private static final String MENU_FEED = "feed";
    private static final String GROUP_READING = "reading";
    private static final String GROUP_SETTINGS = "settings";
    private static final OptionGlyph READ_GLYPH = OptionGlyph.pattern(
            "....#",
            "...#.",
            "#.#..",
            ".#...");
    private static final OptionGlyph JUMP_GLYPH = OptionGlyph.sprite(
            LostTalesUiSheet.CHEVRON_5, LostTalesUiSheet.CHEVRON_5_HOVER);
    private static final OptionGlyph[] BELL_GLYPHS = {
            OptionGlyph.sprite(LostTalesUiSheet.BELL_EVERYTHING,
                    LostTalesUiSheet.BELL_LIT),
            OptionGlyph.sprite(LostTalesUiSheet.BELL, LostTalesUiSheet.BELL_LIT),
            OptionGlyph.sprite(LostTalesUiSheet.BELL_NOTHING,
                    LostTalesUiSheet.BELL_LIT)};
    private static final OptionGlyph[] FEED_GLYPHS = {
            OptionGlyph.sprite(LostTalesUiSheet.FEED_EVERYTHING,
                    LostTalesUiSheet.FEED_LIT),
            OptionGlyph.sprite(LostTalesUiSheet.FEED, LostTalesUiSheet.FEED_LIT),
            OptionGlyph.sprite(LostTalesUiSheet.FEED_NOTHING,
                    LostTalesUiSheet.FEED_LIT)};
    private static final String WORD_SEPARATOR = ":";
    private static final ToolStrip.Panel AREA_PANEL = new ToolStrip.Panel(
            LostTalesUiSheet.AREA, LostTalesUiSheet.AREA_HOVER,
            "gui.losttales.chat.area.show", "gui.losttales.chat.area.hide");

    private static final String WHISPER_ID_PREFIX = ChatPageIds.WHISPER_PREFIX;
    private static final String NPC_ID_PREFIX = ChatPageIds.NPC_PREFIX;
    private static final char IDENTITY_SEPARATOR = ChatPageIds.SEPARATOR;
    private static final String OWNER_MARK = ChatPageIds.OWNER_MARK;
    private static final String SCOPE_MARK = ChatPageIds.SCOPE_MARK;
    private static final java.util.Map<String, ConversationPage> PLAIN =
            new java.util.concurrent.ConcurrentHashMap<String, ConversationPage>();

    private final ChatChannel channel;
    private final String partner;
    private final String partnerKey;
    private final String identity;
    private final String identityKey;
    private final String ownerKey;
    private final boolean npc;
    private final int instance;

    private ConversationPage(ChatChannel channel, String partner, String identity,
                    String ownerKey, boolean npc) {
        this(channel, partner, identity, ownerKey, npc, 1);
    }

    private ConversationPage(ChatChannel channel, String partner, String identity,
                             String ownerKey, boolean npc, int instance) {
        this.instance = Math.max(1, Math.min(instance, MAX_INSTANCE));
        this.channel = channel;
        this.partner = partner == null ? "" : partner.trim();
        this.partnerKey = this.partner.toLowerCase(Locale.ROOT);
        String named = identity == null ? "" : identity.trim();
        this.identity = named.length() == 0 ? this.partner : named;
        this.identityKey = this.identity.toLowerCase(Locale.ROOT);
        this.ownerKey = ownerKey == null ? "" : ownerKey.trim().toLowerCase(Locale.ROOT);
        this.npc = npc;
    }

    public static ConversationPage of(ChatChannel channel) {
        if (channel == null || channel == ChatChannel.WHISPER) {
            return null;
        }
        // Made when first asked for, since a server registers its own channels long after this
        // class loads.
        String key = channel.getId();
        ConversationPage cached = PLAIN.get(key);
        if (cached == null || cached.channel != channel) {
            cached = new ConversationPage(channel, "", "", "", false);
            PLAIN.put(key, cached);
        }
        return cached;
    }

    public static ConversationPage from(WindowPage page) {
        return page instanceof ConversationPage ? (ConversationPage)page : null;
    }

    public static ConversationPage frontOf(Window window) {
        return window == null ? null : from(window.getActiveTab());
    }

    public static ConversationPage viewed(ConversationPage page) {
        if (page == null || page.npc || page.ownerKey.length() > 0) {
            return page;
        }
        if (page.isWhisper()) {
            return copy(whisper(page.partner, page.identity,
                    ClientChatIdentities.viewIdentityKey(page)), page.instance);
        }
        if (page.channel == null || !page.channel.isScoped()) {
            return page;
        }
        return copy(of(page.channel,
                ClientChatChannelState.scopeKeyRead(page)), page.instance);
    }

    public static ConversationPage playedConversation(ConversationPage page) {
        if (page == null || page.npc || page.ownerKey.length() > 0) {
            return page == null ? null : page.conversation();
        }
        if (page.isWhisper()) {
            return whisper(page.partner, page.identity,
                    ClientChatIdentities.activeIdentityKey());
        }
        if (page.channel == null || !page.channel.isScoped()) {
            return page.conversation();
        }
        return of(page.channel, ClientChatChannelState.playedScopeKey(page.channel));
    }

    public static ConversationPage row(ConversationPage page) {
        if (page == null || page.npc || page.ownerKey.length() == 0
                || page.isFellowship()) {
            return page;
        }
        return copy(page.isWhisper() ? whisper(page.partner, page.identity)
                : of(page.channel), page.instance);
    }

    public static ConversationPage viewedConversation(ConversationPage page) {
        ConversationPage view = viewed(page);
        return view == null ? null : view.conversation();
    }

    private static ConversationPage copy(ConversationPage page, int instance) {
        return page == null ? null : page.withInstance(instance);
    }

    public static ConversationPage of(ChatChannel channel, String scopeKey) {
        if (channel == null || !channel.isScoped()
                || scopeKey == null || scopeKey.trim().length() == 0) {
            return of(channel);
        }
        return new ConversationPage(channel, "", "", scopeKey, false);
    }

    public static ConversationPage whisper(String partner, String identity) {
        return whisper(partner, identity, "");
    }

    public static ConversationPage whisper(String partner, String identity, String ownerKey) {
        String name = partner == null ? "" : partner.trim();
        return name.length() == 0 ? null
                : new ConversationPage(ChatChannel.WHISPER, name, identity, ownerKey, false);
    }

    public static String ownerKeyOf(UUID characterId) {
        return characterId == null ? "" : characterId.toString().toLowerCase(Locale.ROOT);
    }

    public static ConversationPage npc(String name) {
        String trimmed = name == null ? "" : name.trim();
        return trimmed.length() == 0 ? null
                : new ConversationPage(ChatChannel.WHISPER, trimmed, trimmed, "", true);
    }

    public ChatChannel getChannel() { return this.channel; }
    public String getPartner() { return this.partner; }
    public String getPartnerIdentity() { return this.identity; }
    public String getOwnerKey() { return this.ownerKey; }
    public boolean isWhisper() { return this.channel == ChatChannel.WHISPER; }
    public boolean isFellowship() {
        return this.channel == ChatChannel.FELLOWSHIP && this.ownerKey.length() > 0;
    }
    public boolean isPlaceConversation() {
        return (isWhisper() && !this.npc) || isFellowship();
    }
    public String target() {
        return isWhisper() ? this.partner : isFellowship() ? this.ownerKey : "";
    }
    public boolean isNpc() { return this.npc; }

    // A 1.7.10 client gives a creature a new random id every time it comes into view, so NPC lines
    // get an id from their name.
    public UUID npcSpeakerId() {
        return this.npc ? UUID.nameUUIDFromBytes(
                conversationId().getBytes(StandardCharsets.UTF_8)) : null;
    }

    @Override
    public String id() {
        return instanceId(conversationId(), this.instance);
    }

    private String conversationId() {
        if (this.npc) {
            return NPC_ID_PREFIX + this.partner;
        }
        if (!isWhisper()) {
            return this.ownerKey.length() == 0 ? this.channel.getId()
                    : this.channel.getId() + IDENTITY_SEPARATOR
                            + SCOPE_MARK + this.ownerKey;
        }
        return ChatPageIds.whisperConversationId(this.partner, this.identity,
                this.ownerKey);
    }

    @Override
    public int instance() {
        return this.instance;
    }

    @Override
    public ConversationPage withInstance(int instance) {
        return instance == this.instance ? this
                : instance == 1 && this.ownerKey.length() == 0 && !isWhisper()
                        ? of(this.channel)
                        : new ConversationPage(this.channel, this.partner,
                                this.identity, this.ownerKey, this.npc, instance);
    }

    @Override
    public boolean opensMoreThanOnce() {
        return true;
    }

    @Override
    public void forgetCopy() {
        ClientChatIdentities.forget(this);
        ChatSpeechRanges.forget(this);
        if (this.instance > 1) {
            ClientChatChannelViews.forgetCopy(this);
            ChatLayout.forgetCopy(this);
            ClientChatChannelState.forgetCopy(this);
        }
    }

    @Override
    public void duplicatedFrom(WindowPage source) {
        ClientChatIdentities.inherit(from(source), this);
        ChatSpeechRanges.inherit(from(source), this);
    }

    public ConversationPage conversation() {
        return withInstance(1);
    }

    public static ConversationPage fromId(String id) {
        if (id == null) {
            return null;
        }
        ConversationPage conversation = conversationFromId(pageIdIn(id.trim()));
        return conversation == null ? null
                : conversation.withInstance(instanceIn(id.trim()));
    }

    private static ConversationPage conversationFromId(String id) {
        String trimmed = id.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith(WHISPER_ID_PREFIX)) {
            String rest = trimmed.substring(WHISPER_ID_PREFIX.length());
            String owner = "";
            int lastSeparator = rest.lastIndexOf(IDENTITY_SEPARATOR);
            if (lastSeparator >= 0 && rest.substring(lastSeparator + 1)
                    .toLowerCase(Locale.ROOT).startsWith(OWNER_MARK)) {
                owner = rest.substring(lastSeparator + 1 + OWNER_MARK.length());
                rest = rest.substring(0, lastSeparator);
            }
            int separator = rest.indexOf(IDENTITY_SEPARATOR);
            return separator < 0 ? whisper(rest, "", owner)
                    : whisper(rest.substring(0, separator),
                            rest.substring(separator + 1), owner);
        }
        if (trimmed.toLowerCase(Locale.ROOT).startsWith(NPC_ID_PREFIX)) {
            return npc(trimmed.substring(NPC_ID_PREFIX.length()));
        }
        String scope = "";
        String channelPart = trimmed;
        int separator = trimmed.indexOf(IDENTITY_SEPARATOR);
        if (separator >= 0) {
            String rest = trimmed.substring(separator + 1);
            if (!rest.toLowerCase(Locale.ROOT).startsWith(SCOPE_MARK)) {
                return null;
            }
            scope = rest.substring(SCOPE_MARK.length());
            channelPart = trimmed.substring(0, separator);
        }
        ChatChannel channel = ChatChannel.fromId(channelPart);
        if (channel == null || channel == ChatChannel.WHISPER) {
            return null;
        }
        return scope.length() == 0 ? of(channel) : of(channel, scope);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof ConversationPage)) {
            return false;
        }
        ConversationPage page = (ConversationPage)other;
        // By id, not the object, since a server's channels are registered again with every access
        // broadcast.
        return page.channel.getId().equals(this.channel.getId())
                && page.npc == this.npc
                && page.partnerKey.equals(this.partnerKey)
                && page.identityKey.equals(this.identityKey)
                && page.ownerKey.equals(this.ownerKey)
                && page.instance == this.instance;
    }

    @Override
    public int hashCode() {
        return ((((this.channel.getId().hashCode() * 31 + this.partnerKey.hashCode())
                * 31 + this.identityKey.hashCode()) * 31 + this.ownerKey.hashCode()) * 2
                + (this.npc ? 1 : 0)) * 31 + this.instance;
    }

    @Override
    public String title() {
        return ClientChatChannelState.displayName(viewedConversation(this));
    }

    @Override
    public boolean answers(String filter) {
        if (super.answers(filter)) {
            return true;
        }
        if (this.npc || isWhisper() || this.channel == null) {
            return false;
        }
        String code = ChatCodeNames.of(this.channel,
                this.channel != ChatChannel.FACTION ? ""
                        : this.ownerKey.length() > 0 ? this.ownerKey
                        : ClientChatChannelState.scopeKeyRead(this));
        return code != null && WindowMenus.matchesFilter(code, filter);
    }

    @Override
    public int tone() {
        return ClientChatChannelState.displayColor(viewedConversation(this));
    }

    @Override
    public boolean hasIcon() {
        return ChatChannelIcons.iconOf(viewedConversation(this)) != null;
    }

    @Override
    public void drawIcon(Minecraft minecraft, float x, float y, int alpha,
                         TabMark mark) {
        ChatChannelIcons.draw(minecraft, viewedConversation(this), x, y, alpha, mark);
    }

    @Override
    public TabMark mark() {
        if (isWhisper()) {
            return TabMark.pings(ClientChatChannelViews.unreadCount(this));
        }
        int pings = ClientChatChannelViews.unreadPingCount(this);
        if (pings > 0) {
            return TabMark.pings(pings);
        }
        return ClientChatChannelViews.unreadOtherCount(this) > 0
                ? TabMark.UNREAD : TabMark.NONE;
    }

    @Override
    public boolean hasDraft() {
        return !equals(ClientChatChannelState.getSelected())
                && ClientChatChannelState.getDraft(this).length() > 0;
    }

    @Override
    public boolean isMuted() {
        return ChatLayout.isMuted(this);
    }

    @Override
    public boolean isReadOnly() {
        return !ClientChatChannelState.canSend(viewedConversation(this));
    }

    @Override
    public boolean isAvailable() {
        return ClientChatChannelState.isAvailable(conversation());
    }

    @Override
    public ToolStrip.Panel panel() {
        return AREA_PANEL;
    }

    @Override
    public boolean isPanelOut() {
        return !ChatLayout.isAreaHidden(this);
    }

    @Override
    public void togglePanel() {
        ChatLayout.setAreaHidden(this, !ChatLayout.isAreaHidden(this));
    }

    @Override
    public boolean hasMemberList() {
        return true;
    }

    @Override
    public boolean isMemberListOut() {
        return !ChatLayout.isMembersHidden(this);
    }

    @Override
    public void toggleMemberList() {
        ChatLayout.setMembersHidden(this, !ChatLayout.isMembersHidden(this));
    }

    @Override
    public void resetPanels() {
        ChatLayout.resetPanels(this);
    }

    @Override
    public Settings.Place settingsPlace() {
        return Settings.Place.CHAT;
    }

    @Override
    public PageHelp help() {
        List<String> guide = new ArrayList<String>();
        guide.add(StatCollector.translateToLocalFormatted(readersKey(),
                title()));
        if (showsWhisperLog()) {
            guide.add(StatCollector.translateToLocal(WHISPERS_LOGGED_KEY));
        }
        String speaking = speakingKey();
        if (speaking != null) {
            guide.add(StatCollector.translateToLocal(speaking));
        }
        guide.addAll(PageHelp.paragraphs("gui.losttales.help.chat"));
        return new PageHelp(guide, ChatShortcuts.areas());
    }

    static final String WHISPERS_LOGGED_KEY = "gui.losttales.chat.whispers_logged";

    boolean showsWhisperLog() {
        return isWhisper() && !this.npc
                && ClientChatChannelState.whispersLogged();
    }

    private String readersKey() {
        String prefix = "gui.losttales.help.chat.readers.";
        if (isWhisper()) {
            return prefix + (this.npc ? "npc" : "whisper");
        }
        if (this.channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP) {
            return prefix + "fellowship";
        }
        switch (this.channel.getRecipientRule()) {
            case PROXIMITY:
                return prefix + "proximity";
            case FACTION:
                return prefix + "faction";
            case SELF:
                return prefix + "self";
            case CONSOLE_READERS:
                return prefix + "console";
            case OPERATORS:
                return prefix + "operators";
            default:
                return prefix + "everyone";
        }
    }

    private String speakingKey() {
        String prefix = "gui.losttales.help.chat.speaking.";
        if (this.channel.getRecipientRule() == ChatRecipientRule.SELF) {
            return null;
        }
        if (!ChatRolePresentation.isInCharacter(this.channel)) {
            return prefix + "account";
        }
        return prefix + (ChatRolePresentation.speaksAsPlayedCharacter(
                this.channel) ? "played" : "identity");
    }

    @Override
    public List<PageOption> options() {
        List<PageOption> options = new ArrayList<PageOption>(4);
        ConversationPage conversation = this;
        boolean divided = ClientChatChannelViews.unreadDividerLine(conversation) != null;
        boolean unread = ClientChatChannelViews.hasUnread(conversation) || divided;
        options.add(PageOption.action(MENU_MARK_READ,
                word("gui.losttales.chat.page.mark_read"), READ_GLYPH)
                .unavailable(unread ? "" : word("gui.losttales.chat.page.nothing_unread"))
                .inGroup(GROUP_READING, "")
                .reachesEveryPage(word("gui.losttales.chat.page.mark_all_read")));
        options.add(PageOption.action(MENU_JUMP_UNREAD,
                word("gui.losttales.chat.page.jump_unread"), JUMP_GLYPH)
                .unavailable(divided ? "" : word("gui.losttales.chat.page.nothing_unread"))
                .inGroup(GROUP_READING, ""));
        options.add(pick(MENU_FEED, "gui.losttales.chat.page.feed",
                ChatLayout.feedChoice(conversation), FEED_GLYPHS)
                .withSettings(Settings.Place.FEED)
                .reachesEveryPage(word("gui.losttales.chat.page.feed_all")));
        options.add(pick(MENU_NOTIFY, "gui.losttales.chat.page.notify",
                ChatLayout.notification(conversation), BELL_GLYPHS)
                .reachesEveryPage(word("gui.losttales.chat.page.notify_all")));
        options.add(ChatInbox.option(ChatInbox.Kind.CONVERSATIONS)
                .inGroup(GROUP_SETTINGS, ""));
        return options;
    }

    private static PageOption pick(String id, String labelKey,
                                   ChatLineChoice chosen,
                                   OptionGlyph[] glyphs) {
        List<PageOption> words = new ArrayList<PageOption>(3);
        for (ChatLineChoice choice : ChatLineChoice.values()) {
            words.add(PageOption.choice(id + WORD_SEPARATOR + choice.id(),
                    word(choice.labelKey()), choice == chosen,
                    glyphs[choice.ordinal()]).explained(word(
                    "gui.losttales.chat.choice." + id + "." + choice.id())));
        }
        return PageOption.pick(id, word(labelKey), word(chosen.labelKey()),
                glyphs[chosen.ordinal()], words).inGroup(GROUP_SETTINGS, "");
    }

    private static ChatLineChoice wordOf(String pick, String id) {
        String prefix = pick + WORD_SEPARATOR;
        return id.startsWith(prefix)
                ? ChatLineChoice.fromId(id.substring(prefix.length())) : null;
    }

    private static String word(String key) {
        return StatCollector.translateToLocal(key);
    }

    @Override
    public boolean takeOption(String id) {
        ConversationPage conversation = this;
        ChatLineChoice notify = wordOf(MENU_NOTIFY, id);
        if (notify != null) {
            ChatLayout.setNotification(conversation, notify);
            return true;
        }
        ChatLineChoice feed = wordOf(MENU_FEED, id);
        if (feed != null) {
            ChatLayout.setFeedChoice(conversation, feed);
            return true;
        }
        if (MENU_MARK_READ.equals(id)) {
            ClientChatChannelViews.markViewed(conversation);
            ClientChatChannelViews.dismissDivider(conversation);
        } else if (MENU_JUMP_UNREAD.equals(id)) {
            Integer first = ClientChatChannelViews.unreadDividerLine(conversation);
            WindowScreen screen = WindowScreen.current();
            if (screen != null) {
                screen.jumpToTab(this);
            }
            if (first != null) {
                LostTalesChatPresentation.requestJump(first.intValue());
            }
        }
        return false;
    }

    public boolean isConsole() {
        return this.channel == ChatChannel.CONSOLE
                || this.channel == ChatChannel.SERVER_LOG;
    }

    @Override
    public PageCategory category() {
        return isConsole() ? PageCategory.CONSOLES
                : isWhisper() || isNpc() ? PageCategory.WHISPERS
                : PageCategory.CHANNELS;
    }

    @Override
    public String searchPrompt() {
        return StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.message_search.prompt", title());
    }

    @Override
    public boolean walksSearch() {
        return true;
    }

    @Override
    public int searchFound() {
        return ChatSearch.matchCount(this);
    }

    @Override
    public String searchCount() {
        return ChatSearch.position(this) + "/" + ChatSearch.matchCount(this);
    }

    @Override
    public boolean isKeptInLayout() {
        return !isWhisper() && this.ownerKey.length() == 0;
    }
}
