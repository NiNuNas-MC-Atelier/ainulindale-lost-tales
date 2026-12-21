package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatIdentityPacket;
import com.ninuna.losttales.network.packet.LostTalesChatIdentitySyncPacket;
import com.ninuna.losttales.chat.ChatFellowship;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;

public final class ClientChatIdentitySelection {
    private static List<UUID> requested;
    private static List<UUID> confirmed;
    private static List<ChatFellowship> fellowships = Collections.emptyList();
    private static boolean accountKnown;
    private static Set<String> accountFellowships = Collections.emptySet();
    private static long requestedAt;

    private ClientChatIdentitySelection() {}

    public static void update() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.theWorld == null
                || ClientCharacterRosterCache.getSnapshot() == null) { return; }
        List<UUID> reading = ClientChatIdentities.readCharacters();
        if (reading.size() > LostTalesChatIdentityPacket.MAX_READ) {
            reading = reading.subList(0, LostTalesChatIdentityPacket.MAX_READ);
        }
        long now = System.nanoTime();
        boolean same = reading.equals(requested);
        if (same && (reading.equals(confirmed) || now - requestedAt < 2000000000L)) { return; }
        requested = reading;
        requestedAt = now;
        LostTalesNetworkHandler.CHANNEL.sendToServer(new LostTalesChatIdentityPacket(reading));
    }

    public static void accept(LostTalesChatIdentitySyncPacket packet) {
        if (packet == null || packet.isMalformed()) { return; }
        confirmed = packet.getCharacterIds();
        fellowships = packet.getFellowships();
        accountKnown = packet.isAccountKnown();
        Set<String> keys = new HashSet<String>();
        for (UUID id : packet.getAccountFellowshipIds()) {
            keys.add(ConversationPage.ownerKeyOf(id));
        }
        accountFellowships = Collections.unmodifiableSet(keys);
        ChatLayout.dropFellowshipsLeft();
    }

    static List<ChatFellowship> fellowships() {
        return fellowships;
    }

    static ChatFellowship fellowship(String key) {
        for (ChatFellowship fellowship : fellowships()) {
            if (ConversationPage.ownerKeyOf(fellowship.getId()).equals(key)) {
                return fellowship;
            }
        }
        return null;
    }

    static boolean keepsFellowship(String key) {
        return keeps(key, fellowship(key) != null, accountKnown,
                accountFellowships);
    }

    static boolean keeps(String key, boolean played, boolean known,
                         Collection<String> account) {
        return played || !known || account != null && account.contains(key);
    }

    static String travellingKey() {
        List<ChatFellowship> all = fellowships();
        return all.isEmpty() ? "" : ConversationPage.ownerKeyOf(all.get(0).getId());
    }

    public static void clear() {
        requested = null;
        confirmed = null;
        fellowships = Collections.emptyList();
        accountKnown = false;
        accountFellowships = Collections.emptySet();
        requestedAt = 0L;
    }
}
