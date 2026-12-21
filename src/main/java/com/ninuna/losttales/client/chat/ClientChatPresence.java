package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.ChatStatusLine;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatPresencePacket;
import com.ninuna.losttales.network.packet.LostTalesChatPresenceSyncPacket;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class ClientChatPresence {
    private static final Map<UUID, Map<ChatPresenceIdentity, ChatPresence>> SHOWN =
            new HashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
    private static final Map<ChatPresenceIdentity, ChatPresence> CHOSEN =
            new LinkedHashMap<ChatPresenceIdentity, ChatPresence>();
    private static final Map<UUID, Map<ChatPresenceIdentity, String>> SHOWN_LINES =
            new HashMap<UUID, Map<ChatPresenceIdentity, String>>();
    private static final Map<ChatPresenceIdentity, String> CHOSEN_LINES =
            new LinkedHashMap<ChatPresenceIdentity, String>();
    private static String serverKey = "";
    private static boolean discordStatuses;
    private static boolean statePending;
    private static boolean idle;
    private static long lastActivityNanos;
    private static boolean sampled;
    private static int mouseX;
    private static int mouseY;
    private static double posX;
    private static double posY;
    private static double posZ;
    private static float yaw;
    private static float pitch;

    private ClientChatPresence() {}

    public static synchronized void beginSession(String key) {
        SHOWN.clear();
        CHOSEN.clear();
        SHOWN_LINES.clear();
        CHOSEN_LINES.clear();
        serverKey = key == null ? "" : key;
        CHOSEN.putAll(ClientChatPresenceChoices.forPlace(serverKey));
        CHOSEN_LINES.putAll(ClientChatPresenceChoices.linesForPlace(serverKey));
        statePending = true;
        idle = false;
        sampled = false;
        lastActivityNanos = System.nanoTime();
    }

    public static synchronized void accept(LostTalesChatPresenceSyncPacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        for (Map.Entry<UUID, Map<ChatPresenceIdentity, ChatPresence>> account
                : packet.getAccounts().entrySet()) {
            Map<ChatPresenceIdentity, String> lines =
                    packet.getLines().get(account.getKey());
            if (account.getValue().isEmpty()) {
                SHOWN.remove(account.getKey());
                SHOWN_LINES.remove(account.getKey());
            } else {
                SHOWN.put(account.getKey(),
                        new HashMap<ChatPresenceIdentity, ChatPresence>(
                                account.getValue()));
                SHOWN_LINES.put(account.getKey(), lines == null
                        ? new HashMap<ChatPresenceIdentity, String>()
                        : new HashMap<ChatPresenceIdentity, String>(lines));
            }
        }
    }

    public static synchronized String lineOf(UUID account,
                                             ChatPresenceIdentity identity) {
        Map<ChatPresenceIdentity, String> lines =
                account == null ? null : SHOWN_LINES.get(account);
        String line = lines == null || identity == null ? null
                : lines.get(identity);
        return line == null ? "" : ChatStatusLine.clean(line);
    }

    public static synchronized String chosenLine(ChatPresenceIdentity identity) {
        String line = identity == null ? null : CHOSEN_LINES.get(identity);
        return line == null ? "" : line;
    }

    public static void setLine(ChatPresenceIdentity identity, String line) {
        if (identity == null) {
            return;
        }
        String cleaned = ChatStatusLine.clean(line);
        String key;
        synchronized (ClientChatPresence.class) {
            if (cleaned.length() == 0) {
                CHOSEN_LINES.remove(identity);
            } else {
                CHOSEN_LINES.put(identity, cleaned);
            }
            key = serverKey;
        }
        ClientChatPresenceChoices.rememberLine(key, identity, cleaned);
        send();
    }

    public static synchronized ChatPresence presenceOf(UUID account,
                                                       ChatPresenceIdentity identity) {
        Map<ChatPresenceIdentity, ChatPresence> shown =
                account == null ? null : SHOWN.get(account);
        ChatPresence presence = shown == null || identity == null ? null
                : shown.get(identity);
        return presence == null ? ChatPresence.OFFLINE : presence;
    }

    public static synchronized boolean showsDiscordStatuses() {
        return discordStatuses;
    }

    public static synchronized void setDiscordStatuses(boolean shown) {
        discordStatuses = shown;
    }

    public static synchronized ChatPresence chosen(ChatPresenceIdentity identity) {
        ChatPresence presence = identity == null ? null : CHOSEN.get(identity);
        return presence == null ? ChatPresence.ONLINE : presence;
    }

    public static void choose(ChatPresenceIdentity identity,
                              ChatPresence presence) {
        if (identity == null || presence == null || !presence.isChoosable()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        UUID self = minecraft == null || minecraft.thePlayer == null ? null
                : minecraft.thePlayer.getUniqueID();
        String key;
        synchronized (ClientChatPresence.class) {
            if (presence == ChatPresence.ONLINE) {
                CHOSEN.remove(identity);
            } else {
                CHOSEN.put(identity, presence);
            }
            idle = false;
            lastActivityNanos = System.nanoTime();
            key = serverKey;
            showOwn(self, identity, presence);
        }
        ClientChatPresenceChoices.remember(key, identity, presence);
        send();
        ClientChatMembers.askAgain();
    }

    private static void showOwn(UUID self, ChatPresenceIdentity identity,
                                ChatPresence chosen) {
        if (self == null) {
            return;
        }
        Map<ChatPresenceIdentity, ChatPresence> shown = SHOWN.get(self);
        ChatPresence seen = chosen.shownToOthers();
        if (seen == ChatPresence.OFFLINE) {
            if (shown != null) {
                shown.remove(identity);
            }
            return;
        }
        if (shown == null) {
            shown = new HashMap<ChatPresenceIdentity, ChatPresence>();
            SHOWN.put(self, shown);
        }
        shown.put(identity, seen);
    }

    static ChatPresenceIdentity speakerOf(WindowPage page) {
        ClientChatIdentities.Identity identity =
                ClientChatIdentities.effectiveFor(page);
        return identity == null || identity.account
                ? ChatPresenceIdentity.ACCOUNT
                : ChatPresenceIdentity.character(identity.characterId);
    }

    static boolean holdsCues(ConversationPage page) {
        return chosen(speakerOf(page)) == ChatPresence.DO_NOT_DISTURB;
    }

    public static void onClientTick(Minecraft minecraft) {
        if (minecraft == null || minecraft.thePlayer == null
                || minecraft.theWorld == null) {
            return;
        }
        boolean tell;
        synchronized (ClientChatPresence.class) {
            tell = statePending;
            statePending = false;
            boolean active = sample(minecraft.thePlayer);
            long now = System.nanoTime();
            ChatAutoAway.Change change = ChatAutoAway.step(active, now,
                    lastActivityNanos, idle);
            if (active) {
                lastActivityNanos = now;
            }
            if (change == ChatAutoAway.Change.GO_IDLE) {
                idle = true;
                tell = true;
            } else if (change == ChatAutoAway.Change.COME_BACK) {
                idle = false;
                tell = true;
            }
        }
        if (tell) {
            send();
        }
    }

    private static boolean sample(EntityPlayer player) {
        boolean active = false;
        boolean first = !sampled;
        sampled = true;
        if (Mouse.isCreated()) {
            int x = Mouse.getX();
            int y = Mouse.getY();
            if (x != mouseX || y != mouseY) {
                active = !first;
                mouseX = x;
                mouseY = y;
            }
            active |= Mouse.isButtonDown(0) || Mouse.isButtonDown(1)
                    || Mouse.isButtonDown(2);
        }
        if (player.posX != posX || player.posY != posY || player.posZ != posZ
                || player.rotationYaw != yaw || player.rotationPitch != pitch) {
            active |= !first;
            posX = player.posX;
            posY = player.posY;
            posZ = player.posZ;
            yaw = player.rotationYaw;
            pitch = player.rotationPitch;
        }
        return active || anyKeyDown();
    }

    private static boolean anyKeyDown() {
        if (!Keyboard.isCreated()) {
            return false;
        }
        for (int key = 1; key < 256; key++) {
            if (Keyboard.isKeyDown(key)) {
                return true;
            }
        }
        return false;
    }

    private static void send() {
        LostTalesChatPresencePacket packet;
        synchronized (ClientChatPresence.class) {
            packet = new LostTalesChatPresencePacket(idle,
                    new LinkedHashMap<ChatPresenceIdentity, ChatPresence>(CHOSEN),
                    new LinkedHashMap<ChatPresenceIdentity, String>(CHOSEN_LINES));
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(packet);
    }

    public static synchronized void clear() {
        SHOWN.clear();
        CHOSEN.clear();
        SHOWN_LINES.clear();
        CHOSEN_LINES.clear();
        serverKey = "";
        discordStatuses = false;
        statePending = false;
        idle = false;
        lastActivityNanos = 0L;
        sampled = false;
    }
}
