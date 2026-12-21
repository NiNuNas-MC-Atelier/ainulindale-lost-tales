package com.ninuna.losttales.armour;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// The items each of the four slots takes and the bonus all four give. A relic set only takes pieces
// with its relic mark.
public final class NamedSet {
    private final String id;
    private final boolean relic;
    private final Map<ArmourSlot, List<String>> slots;
    private final List<SetBonus> bonuses;
    private final String name;
    private final Map<ArmourSlot, String> pieceNames;
    private final Map<ArmourSlot, String> pieceLore;

    public NamedSet(String id, boolean relic, Map<ArmourSlot, List<String>> slots,
                    List<SetBonus> bonuses, String name, Map<ArmourSlot, String> pieceNames,
                    Map<ArmourSlot, String> pieceLore) {
        this.id = id == null ? "" : id;
        this.relic = relic;
        Map<ArmourSlot, List<String>> slotCopy =
                new EnumMap<ArmourSlot, List<String>>(ArmourSlot.class);
        for (ArmourSlot slot : ArmourSlot.values()) {
            List<String> items = slots == null ? null : slots.get(slot);
            slotCopy.put(slot, Collections.unmodifiableList(items == null
                    ? new ArrayList<String>() : new ArrayList<String>(items)));
        }
        this.slots = Collections.unmodifiableMap(slotCopy);
        this.bonuses = Collections.unmodifiableList(bonuses == null
                ? new ArrayList<SetBonus>() : new ArrayList<SetBonus>(bonuses));
        this.name = name == null ? "" : name;
        this.pieceNames = words(pieceNames);
        this.pieceLore = words(pieceLore);
    }

    private static Map<ArmourSlot, String> words(Map<ArmourSlot, String> written) {
        Map<ArmourSlot, String> copy = new EnumMap<ArmourSlot, String>(ArmourSlot.class);
        if (written != null) {
            copy.putAll(written);
        }
        return Collections.unmodifiableMap(copy);
    }

    public String getId() {
        return this.id;
    }

    public boolean isRelic() {
        return this.relic;
    }

    public List<String> items(ArmourSlot slot) {
        return this.slots.get(slot);
    }

    public Map<ArmourSlot, List<String>> getSlots() {
        return this.slots;
    }

    public List<SetBonus> getBonuses() {
        return this.bonuses;
    }

    public String getName() {
        return this.name;
    }

    public String pieceName(ArmourSlot slot) {
        String written = this.pieceNames.get(slot);
        return written == null ? "" : written;
    }

    public String pieceLore(ArmourSlot slot) {
        String written = this.pieceLore.get(slot);
        return written == null ? "" : written;
    }

    public Map<ArmourSlot, String> getPieceNames() {
        return this.pieceNames;
    }

    public Map<ArmourSlot, String> getPieceLore() {
        return this.pieceLore;
    }
}
