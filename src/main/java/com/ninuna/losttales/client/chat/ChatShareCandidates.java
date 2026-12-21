package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareReference;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerStore;
import com.ninuna.losttales.client.mapmarker.LostTalesClientMapMarkerVisibility;
import com.ninuna.losttales.client.mapmarker.LostTalesMapMarkerData;
import com.ninuna.losttales.client.quest.ClientQuestCatalog;
import com.ninuna.losttales.client.quest.ClientQuestEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

// Ordered the same everywhere, so [i:Name#2] means the same stack in the pickers, the list and on
// send. The server checks every reference itself.
final class ChatShareCandidates {
    static final int HOTBAR_END = 8;
    static final int ARMOR_START = 36;

    private ChatShareCandidates() {}

    static List<ItemEntry> items(EntityPlayer player) {
        if (player == null || player.inventory == null) {
            return Collections.emptyList();
        }
        List<ItemEntry> entries = new ArrayList<ItemEntry>();
        List<String> seenNames = new ArrayList<String>();
        List<Integer> seenCounts = new ArrayList<Integer>();
        for (int slot = 0; slot <= ChatShareReference.MAX_ITEM_SLOT; slot++) {
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack == null || stack.getItem() == null
                    || stack.stackSize <= 0) {
                continue;
            }
            String name = ChatShareTokenParser.plainName(stack.getDisplayName());
            int ordinal = nextOrdinal(seenNames, seenCounts, name);
            if (ordinal > 0) {
                entries.add(new ItemEntry(slot, stack, name, ordinal));
            }
        }
        return entries;
    }

    static List<MarkerEntry> markers() {
        List<LostTalesMapMarkerData> reached = new ArrayList<LostTalesMapMarkerData>();
        for (LostTalesMapMarkerData marker
                : LostTalesClientMapMarkerStore.getAllMarkers()) {
            if (marker != null && marker.getId() != null
                    && marker.getId().length() > 0
                    && LostTalesClientMapMarkerVisibility.isVisited(marker)) {
                reached.add(marker);
            }
        }
        return markers(reached);
    }

    static List<MarkerEntry> markers(List<LostTalesMapMarkerData> reached) {
        List<MarkerEntry> entries = new ArrayList<MarkerEntry>();
        List<String> seenNames = new ArrayList<String>();
        List<Integer> seenCounts = new ArrayList<Integer>();
        List<String> seenGiven = new ArrayList<String>();
        List<Integer> seenGivenCounts = new ArrayList<Integer>();
        for (LostTalesMapMarkerData marker : reached) {
            String name = ChatShareTokenParser.plainName(marker.getName());
            int ordinal = nextOrdinal(seenNames, seenCounts, name);
            if (ordinal > 0) {
                String given = ChatShareTokenParser.plainName(
                        marker.getGivenName() == null ? "" : marker.getGivenName());
                entries.add(new MarkerEntry(marker, name, ordinal, given,
                        nextOrdinal(seenGiven, seenGivenCounts, given)));
            }
        }
        return entries;
    }

    static List<QuestEntry> quests() {
        List<QuestEntry> entries = new ArrayList<QuestEntry>();
        List<String> seenNames = new ArrayList<String>();
        List<Integer> seenCounts = new ArrayList<Integer>();
        for (ClientQuestEntry quest : ClientQuestCatalog.getEntries(
                net.minecraft.client.Minecraft.getMinecraft())) {
            if (quest == null || !quest.isActive()
                    || quest.getSource() == ClientQuestEntry.Source.WORLD) {
                continue;
            }
            String name = ChatShareTokenParser.plainName(quest.getTitle());
            int ordinal = nextOrdinal(seenNames, seenCounts, name);
            if (ordinal > 0) {
                entries.add(new QuestEntry(quest, name, ordinal));
            }
        }
        return entries;
    }

    private static int nextOrdinal(List<String> seenNames,
                                   List<Integer> seenCounts, String name) {
        if (name.length() == 0
                || name.length() > ChatShareTokenParser.MAX_NAME_LENGTH) {
            return 0;
        }
        String key = ChatShareTokenParser.normalizeName(name);
        int position = seenNames.indexOf(key);
        int ordinal;
        if (position < 0) {
            seenNames.add(key);
            seenCounts.add(Integer.valueOf(1));
            ordinal = 1;
        } else {
            ordinal = seenCounts.get(position).intValue() + 1;
            seenCounts.set(position, Integer.valueOf(ordinal));
        }
        return ordinal > ChatShareTokenParser.MAX_ORDINAL ? 0 : ordinal;
    }

    static boolean sameItems(List<ItemEntry> left, List<ItemEntry> right) {
        if (left.size() != right.size()) {
            return false;
        }
        for (int index = 0; index < left.size(); index++) {
            ItemEntry a = left.get(index);
            ItemEntry b = right.get(index);
            if (a.slot != b.slot || a.ordinal != b.ordinal
                    || !a.name.equals(b.name)
                    || !ItemStack.areItemStacksEqual(a.stack, b.stack)) {
                return false;
            }
        }
        return true;
    }

    abstract static class Entry {
        final String name;
        final int ordinal;

        Entry(String name, int ordinal) {
            this.name = name;
            this.ordinal = ordinal;
        }

        abstract ChatShareKind kind();

        String label() {
            return this.ordinal > 1
                    ? this.name + " (" + this.ordinal + ")" : this.name;
        }

        String token() {
            return ChatShareTokenParser.buildToken(kind(), this.name,
                    this.ordinal);
        }

        boolean matchesToken(ChatShareTokenParser.Token token) {
            return token != null && token.kind == kind()
                    && token.ordinal == this.ordinal
                    && token.normalizedName().equals(
                            ChatShareTokenParser.normalizeName(this.name));
        }
    }

    static final class ItemEntry extends Entry {
        final int slot;
        final ItemStack stack;

        ItemEntry(int slot, ItemStack stack, String name, int ordinal) {
            super(name, ordinal);
            this.slot = slot;
            this.stack = stack;
        }

        @Override
        ChatShareKind kind() {
            return ChatShareKind.ITEM;
        }
    }

    static final class MarkerEntry extends Entry {
        final LostTalesMapMarkerData marker;
        final String givenName;
        final int givenOrdinal;

        MarkerEntry(LostTalesMapMarkerData marker, String name,
                    int ordinal, String givenName, int givenOrdinal) {
            super(name, ordinal);
            this.marker = marker;
            this.givenName = givenName;
            this.givenOrdinal = givenOrdinal;
        }

        @Override
        ChatShareKind kind() {
            return ChatShareKind.MARKER;
        }

        @Override
        boolean matchesToken(ChatShareTokenParser.Token token) {
            return super.matchesToken(token)
                    || token != null && token.kind == kind()
                    && this.givenOrdinal > 0
                    && token.ordinal == this.givenOrdinal
                    && token.normalizedName().equals(
                            ChatShareTokenParser.normalizeName(this.givenName));
        }

        boolean answers(String loweredQuery) {
            return ChatShareTokenParser.normalizeName(this.name).contains(loweredQuery)
                    || ChatShareTokenParser.normalizeName(this.givenName)
                            .contains(loweredQuery)
                    || this.marker.getId().toLowerCase(Locale.ROOT)
                            .contains(loweredQuery);
        }
    }

    static final class QuestEntry extends Entry {
        final ClientQuestEntry quest;

        QuestEntry(ClientQuestEntry quest, String name, int ordinal) {
            super(name, ordinal);
            this.quest = quest;
        }

        @Override
        ChatShareKind kind() {
            return ChatShareKind.QUEST;
        }
    }
}
