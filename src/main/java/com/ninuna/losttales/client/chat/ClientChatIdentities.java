package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.CharacterSummary;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.client.character.ClientLoreCharacterCache;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.network.packet.LostTalesChatSendPacket;
import com.ninuna.losttales.permission.LostTalesCapability;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.client.Minecraft;

final class ClientChatIdentities {
    static final class Identity {
        final boolean account;
        final UUID characterId;
        final String name;
        final String skinId;

        Identity(boolean account, UUID characterId, String name,
                   String skinId) {
            this.account = account;
            this.characterId = characterId;
            this.name = name == null ? "" : name;
            this.skinId = skinId == null ? "" : skinId;
        }
    }

    private static final class Voice {
        final UUID characterId;
        final boolean narrating;

        Voice(UUID characterId, boolean narrating) {
            this.characterId = characterId;
            this.narrating = narrating;
        }
    }

    private static final Map<String, Voice> VOICES = new HashMap<String, Voice>();
    private static final Map<String, Map<String, Voice>> KEPT =
            new LinkedHashMap<String, Map<String, Voice>>();
    static final String VOICE_LINE = "voice";
    private static final String NONE = "-";
    private static final String NARRATOR = "narrator";

    private ClientChatIdentities() {}

    private static String voiceKey(ConversationPage page) {
        ConversationPage row = ConversationPage.row(page);
        return row == null ? null : row.id();
    }

    private static synchronized Voice voiceOf(ConversationPage page) {
        String key = voiceKey(page);
        return key == null ? null : VOICES.get(key);
    }

    private static synchronized void setVoice(ConversationPage page, Voice voice) {
        String key = voiceKey(page);
        if (key == null) {
            return;
        }
        if (voice == null || (voice.characterId == null && !voice.narrating)) {
            VOICES.remove(key);
        } else {
            VOICES.put(key, voice);
        }
    }

    static void select(ConversationPage page, Identity identity) {
        if (choose(page, identity)) {
            WindowLayout.persist();
        }
    }

    private static synchronized boolean choose(ConversationPage page, Identity identity) {
        if (identity == null || identity.account || !isHeld(identity.characterId)) {
            return false;
        }
        setVoice(page, new Voice(identity.characterId, false));
        return true;
    }

    static synchronized void holdAs(ConversationPage page, String ownerKey) {
        UUID characterId = characterOf(ownerKey);
        if (characterId != null && !ownerKey.equals(activeIdentityKey())) {
            setVoice(page, new Voice(characterId, false));
        }
    }

    static synchronized void inherit(ConversationPage source, ConversationPage copy) {
        Voice voice = voiceOf(source);
        if (voice != null) {
            setVoice(copy, voice);
        }
    }

    static synchronized void forget(ConversationPage copy) {
        String key = voiceKey(copy);
        if (key != null) {
            VOICES.remove(key);
        }
    }

    static synchronized Identity viewing(ConversationPage page) {
        UUID chosen = chosenCharacter(page);
        if (chosen != null) {
            return of(ClientCharacterRosterCache.getSnapshot().getCharacter(chosen));
        }
        return played();
    }

    static synchronized String viewIdentityKey(ConversationPage page) {
        UUID chosen = chosenCharacter(page);
        return chosen != null ? ConversationPage.ownerKeyOf(chosen)
                : activeIdentityKey();
    }

    private static UUID chosenCharacter(ConversationPage page) {
        if (page != null && page.isWhisper() && page.getOwnerKey().length() > 0) {
            return characterOf(page.getOwnerKey());
        }
        Voice voice = voiceOf(page);
        return voice != null && voice.characterId != null
                && isHeld(voice.characterId) ? voice.characterId : null;
    }

    public static String activeIdentityKey() {
        CharacterSummary active = activeCharacter();
        return ConversationPage.ownerKeyOf(active == null ? null : active.getCharacterId());
    }

    static synchronized List<UUID> readCharacters() {
        Set<UUID> read = new TreeSet<UUID>();
        String played = activeIdentityKey();
        Iterator<Map.Entry<String, Voice>> entries = VOICES.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<String, Voice> entry = entries.next();
            ConversationPage copy = ConversationPage.fromId(entry.getKey());
            UUID characterId = entry.getValue().characterId;
            if (copy == null || !WindowLayout.holds(copy)) {
                continue;
            }
            if (characterId != null && isHeld(characterId)
                    && !ConversationPage.ownerKeyOf(characterId).equals(played)) {
                read.add(characterId);
            }
        }
        return new ArrayList<UUID>(read);
    }

    static synchronized boolean isRead(String ownerKey) {
        if (ownerKey == null) {
            return false;
        }
        if (ownerKey.equals(activeIdentityKey())) {
            return true;
        }
        for (UUID characterId : readCharacters()) {
            if (ConversationPage.ownerKeyOf(characterId).equals(ownerKey)) {
                return true;
            }
        }
        return false;
    }

    static synchronized String inUseKey() {
        return activeIdentityKey() + readCharacters();
    }

    static synchronized boolean isNarrating(ConversationPage page) {
        Voice voice = voiceOf(page);
        return voice != null && voice.narrating
                && ClientChatChannelState.holds(LostTalesCapability.CHAT_NARRATE);
    }

    static void setNarrating(ConversationPage page, boolean on) {
        if (narrate(page, on)) {
            WindowLayout.persist();
        }
    }

    private static synchronized boolean narrate(ConversationPage page, boolean on) {
        if (isNarrating(page) == on) {
            return false;
        }
        Voice voice = voiceOf(page);
        setVoice(page, new Voice(voice == null ? null : voice.characterId, on));
        return true;
    }

    static synchronized Identity effectiveFor(WindowPage page) {
        if (page != null && !(page instanceof ConversationPage)) {
            return played();
        }
        ConversationPage chat = (ConversationPage)page;
        if (!speaksInCharacter(chat)) {
            return accountIdentity();
        }
        return speaksAsPlayed(chat) ? played() : viewing(chat);
    }

    static boolean narratesOn(WindowPage page) {
        return page instanceof ConversationPage
                && speaksInCharacter((ConversationPage)page)
                && isNarrating((ConversationPage)page);
    }

    static boolean picksIdentity(WindowPage page) {
        return page instanceof ConversationPage && picksIdentity((ConversationPage)page);
    }

    static boolean speaksAsPlayed(ConversationPage page) {
        return page != null && ChatRolePresentation.speaksAsPlayedCharacter(page.getChannel());
    }

    static boolean picksIdentity(ConversationPage page) {
        return speaksInCharacter(page) && !speaksAsPlayed(page);
    }

    static synchronized Identity played() {
        CharacterSummary active = activeCharacter();
        return active == null ? accountIdentity() : of(active);
    }

    static boolean speaksInCharacter(ConversationPage page) {
        return page != null && ChatRolePresentation.isInCharacter(page.getChannel());
    }

    static synchronized int wireKind(ConversationPage page) {
        if (!speaksInCharacter(page)) {
            return LostTalesChatSendPacket.IDENTITY_ACCOUNT;
        }
        return speaksAsPlayed(page) || chosenCharacter(page) == null
                ? LostTalesChatSendPacket.IDENTITY_DEFAULT
                : LostTalesChatSendPacket.IDENTITY_CHARACTER;
    }

    static synchronized UUID wireCharacterId(ConversationPage page) {
        return wireKind(page) == LostTalesChatSendPacket.IDENTITY_CHARACTER
                ? chosenCharacter(page) : null;
    }

    static synchronized UUID reactorIdOf(ConversationPage copy) {
        Identity identity = copy == null ? played() : effectiveFor(copy);
        if (identity.account) {
            Minecraft minecraft = Minecraft.getMinecraft();
            return minecraft == null || minecraft.thePlayer == null ? null
                    : minecraft.thePlayer.getUniqueID();
        }
        return identity.characterId;
    }

    static synchronized boolean wireNarrating(ConversationPage page) {
        return narratesOn(page);
    }

    static synchronized boolean isSelected(ConversationPage page, Identity identity) {
        return identity != null && ConversationPage.ownerKeyOf(identity.characterId)
                .equals(viewIdentityKey(page));
    }

    private static UUID characterOf(String ownerKey) {
        if (ownerKey == null || ownerKey.length() == 0) {
            return null;
        }
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        if (roster == null) {
            return null;
        }
        for (CharacterSummary character : roster.getCharacters()) {
            if (character != null && ownerKey.equals(
                    ConversationPage.ownerKeyOf(character.getCharacterId()))) {
                return character.getCharacterId();
            }
        }
        return null;
    }

    private static boolean isHeld(UUID characterId) {
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        return characterId != null && roster != null
                && roster.getCharacter(characterId) != null;
    }

    static Identity accountIdentity() {
        Minecraft minecraft = Minecraft.getMinecraft();
        String name = minecraft == null || minecraft.thePlayer == null
                ? "" : minecraft.thePlayer.getCommandSenderName();
        return new Identity(true, null, name, "");
    }

    static List<Identity> characterIdentities() {
        List<Identity> result = new ArrayList<Identity>();
        CharacterRosterSnapshot roster =
                ClientCharacterRosterCache.getSnapshot();
        if (roster == null) {
            return result;
        }
        for (CharacterSummary summary : roster.getCharacters()) {
            if (summary != null && ClientLoreCharacterCache
                    .findOwnedCharacter(summary.getCharacterId()) == null) {
                result.add(of(summary));
            }
        }
        return result;
    }

    static List<Identity> loreIdentities() {
        List<Identity> result = new ArrayList<Identity>();
        CharacterRosterSnapshot roster =
                ClientCharacterRosterCache.getSnapshot();
        if (roster == null) {
            return result;
        }
        for (CharacterSummary summary : roster.getCharacters()) {
            if (summary != null && ClientLoreCharacterCache
                    .findOwnedCharacter(summary.getCharacterId()) != null) {
                result.add(of(summary));
            }
        }
        return result;
    }

    static synchronized List<Identity> inUse() {
        List<Identity> identities = new ArrayList<Identity>();
        identities.add(played());
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        for (UUID characterId : readCharacters()) {
            CharacterSummary summary = roster == null ? null
                    : roster.getCharacter(characterId);
            if (summary != null) {
                identities.add(of(summary));
            }
        }
        return identities;
    }

    private static Identity of(CharacterSummary summary) {
        return new Identity(false, summary.getCharacterId(),
                summary.getName(), summary.getSkinId());
    }

    private static CharacterSummary activeCharacter() {
        CharacterRosterSnapshot roster =
                ClientCharacterRosterCache.getSnapshot();
        return roster == null ? null : roster.getActiveCharacter();
    }

    static synchronized void clear() {
        VOICES.clear();
    }

    static synchronized void rememberVoices(String place) {
        if (place == null || place.length() == 0) {
            return;
        }
        Map<String, Voice> kept = new LinkedHashMap<String, Voice>();
        for (String id : new java.util.TreeSet<String>(VOICES.keySet())) {
            ConversationPage copy = ConversationPage.fromId(id);
            if (copy != null && !copy.isNpc() && speaksInCharacter(copy)
                    && WindowLayout.holds(copy)) {
                kept.put(id, VOICES.get(id));
            }
        }
        if (kept.isEmpty()) {
            KEPT.remove(place);
        } else {
            KEPT.put(place, kept);
        }
    }

    static synchronized void restoreVoices(String place) {
        Map<String, Voice> kept = place == null ? null : KEPT.get(place);
        if (kept == null) {
            return;
        }
        for (Map.Entry<String, Voice> entry : kept.entrySet()) {
            if (!VOICES.containsKey(entry.getKey())) {
                VOICES.put(entry.getKey(), entry.getValue());
            }
        }
    }

    static synchronized void readVoice(String[] fields) {
        if (fields.length != 5 || !VOICE_LINE.equals(fields[0])
                || fields[1].length() == 0) {
            return;
        }
        ConversationPage copy = ConversationPage.fromId(fields[2]);
        if (copy == null || copy.isNpc() || !copy.equals(ConversationPage.row(copy))) {
            return;
        }
        UUID characterId = null;
        if (!NONE.equals(fields[3])) {
            try {
                characterId = UUID.fromString(fields[3]);
            } catch (IllegalArgumentException notAnId) {
                return;
            }
        }
        boolean narrating = NARRATOR.equals(fields[4]);
        if ((!narrating && !NONE.equals(fields[4]))
                || (characterId == null && !narrating)) {
            return;
        }
        Map<String, Voice> kept = KEPT.get(fields[1]);
        if (kept == null) {
            kept = new LinkedHashMap<String, Voice>();
            KEPT.put(fields[1], kept);
        }
        kept.put(copy.id(), new Voice(characterId, narrating));
    }

    // Tab-separated, since a place can hold spaces.
    static synchronized void describeVoices(List<String> lines) {
        for (Map.Entry<String, Map<String, Voice>> place : KEPT.entrySet()) {
            for (Map.Entry<String, Voice> entry : place.getValue().entrySet()) {
                Voice voice = entry.getValue();
                lines.add(VOICE_LINE + "\t" + place.getKey() + "\t" + entry.getKey()
                        + "\t" + (voice.characterId == null ? NONE : voice.characterId.toString())
                        + "\t" + (voice.narrating ? NARRATOR : NONE));
            }
        }
    }

    static synchronized void clearKept() {
        KEPT.clear();
    }
}
