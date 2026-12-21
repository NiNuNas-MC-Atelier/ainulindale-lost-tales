package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.character.identity.RoleplayCharacterIdentityHook;
import com.ninuna.losttales.character.server.CharacterJoin;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatSystemLineClassifier;
import com.ninuna.losttales.chat.server.ChatPresenceService;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

// Announcements are posted from the broadcast seam the coremod patches into
// ServerConfigurationManager.sendChatMsg. Joins and leaves come from FML's login and logout events,
// so the line id waits here for them.
public final class DiscordGameEventRelay {
    // What EntityPlayer.func_145748_c_ puts on a player name.
    private static final String WHISPER_COMMAND_PREFIX = "/msg ";
    private static final int MAX_WAITING_LINES = 64;
    private static final Map<String, Long> WAITING_LINES =
            new LinkedHashMap<String, Long>();

    DiscordGameEventRelay() {}

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event == null || !(event.player instanceof EntityPlayerMP)
                || CharacterJoin.isWaiting(event.player)) {
            return;
        }
        announceJoin((EntityPlayerMP)event.player);
    }

    public static void announceJoin(EntityPlayerMP player) {
        if (player == null || ChatPresenceService.playsInvisible(player)) {
            return;
        }
        LostTalesDiscordBridge bridge = LostTalesDiscordBridge.getInstance();
        bridge.announce(DiscordServerNotices.playerJoined(
                player.getCommandSenderName(),
                DiscordAvatarUrl.forPlayer(player)),
                takeLine(ChatSystemLineClassifier.Kind.JOIN,
                        player.getCommandSenderName()),
                ChatSystemLineClassifier.channelOf(
                        ChatSystemLineClassifier.Kind.JOIN));
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event == null || !(event.player instanceof EntityPlayerMP)
                || CharacterJoin.isWaiting(event.player)
                || ChatPresenceService.playsInvisible((EntityPlayerMP)event.player)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP)event.player;
        LostTalesDiscordBridge bridge = LostTalesDiscordBridge.getInstance();
        bridge.announce(DiscordServerNotices.playerLeft(
                player.getCommandSenderName(),
                DiscordAvatarUrl.forPlayer(player)),
                takeLine(ChatSystemLineClassifier.Kind.LEAVE,
                        player.getCommandSenderName()),
                ChatSystemLineClassifier.channelOf(
                        ChatSystemLineClassifier.Kind.LEAVE));
    }

    public static void onServerBroadcast(IChatComponent message,
                                         long messageId) {
        LostTalesDiscordBridge bridge = LostTalesDiscordBridge.getInstance();
        if (message == null || !bridge.isPosting()) {
            return;
        }
        ChatSystemLineClassifier.Kind kind =
                ChatSystemLineClassifier.kindOf(message);
        switch (kind) {
            case JOIN:
            case LEAVE:
                noteLine(kind, subjectAccountName(message), messageId);
                return;
            default:
                DiscordNotice notice = noticeFor(message);
                if (notice != null) {
                    bridge.announce(notice, messageId,
                            ChatSystemLineClassifier.channelOf(kind));
                }
        }
    }

    public static synchronized void clear() {
        WAITING_LINES.clear();
    }

    static synchronized void noteLine(ChatSystemLineClassifier.Kind kind,
                                      String account, long messageId) {
        if (account == null || account.length() == 0
                || !ChatMessageIds.isServerId(messageId)) {
            return;
        }
        String key = keyOf(kind, account);
        WAITING_LINES.remove(key);
        WAITING_LINES.put(key, Long.valueOf(messageId));
        Iterator<String> oldest = WAITING_LINES.keySet().iterator();
        while (WAITING_LINES.size() > MAX_WAITING_LINES && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized long takeLine(ChatSystemLineClassifier.Kind kind,
                                      String account) {
        if (account == null) {
            return ChatMessageIds.NONE;
        }
        Long line = WAITING_LINES.remove(keyOf(kind, account));
        return line == null ? ChatMessageIds.NONE : line.longValue();
    }

    private static String keyOf(ChatSystemLineClassifier.Kind kind,
                                String account) {
        return kind.name() + ':' + account.trim().toLowerCase(Locale.ROOT);
    }

    static DiscordNotice noticeFor(IChatComponent message) {
        ChatSystemLineClassifier.Kind kind =
                ChatSystemLineClassifier.kindOf(message);
        if (kind != ChatSystemLineClassifier.Kind.DEATH
                && kind != ChatSystemLineClassifier.Kind.ACHIEVEMENT) {
            return null;
        }
        EntityPlayerMP subject = LostTalesServerPlayers.findOnline(
                subjectAccountName(message));
        String text = RoleplayCharacterIdentityHook.resolveSubjectName(
                message, subject).getUnformattedText();
        if (text == null || text.trim().length() == 0) {
            return null;
        }
        String icon = DiscordAvatarUrl.forPlayer(subject);
        return kind == ChatSystemLineClassifier.Kind.DEATH
                ? DiscordServerNotices.playerDied(text, icon)
                : DiscordServerNotices.achievement(text, icon);
    }

    // Vanilla fills the name's click event with /msg <account>, whatever the visible text became.
    static String subjectAccountName(IChatComponent message) {
        if (!(message instanceof ChatComponentTranslation)) {
            return "";
        }
        Object[] arguments = ((ChatComponentTranslation)message).getFormatArgs();
        if (arguments == null || arguments.length == 0
                || !(arguments[0] instanceof IChatComponent)) {
            return "";
        }
        IChatComponent subject = (IChatComponent)arguments[0];
        ClickEvent click = subject.getChatStyle() == null ? null
                : subject.getChatStyle().getChatClickEvent();
        String value = click == null ? null : click.getValue();
        if (value == null || !value.startsWith(WHISPER_COMMAND_PREFIX)) {
            return "";
        }
        return value.substring(WHISPER_COMMAND_PREFIX.length()).trim();
    }
}
