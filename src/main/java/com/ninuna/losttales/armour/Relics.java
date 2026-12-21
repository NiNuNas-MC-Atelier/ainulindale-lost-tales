package com.ninuna.losttales.armour;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class Relics {
    public static final String TAG = "losttales_relic";

    private Relics() {}

    public static String relicOf(ItemStack stack) {
        if (stack == null || !stack.hasTagCompound()) {
            return "";
        }
        String relic = stack.getTagCompound().getString(TAG);
        return ArmourFiles.isId(relic) ? relic : "";
    }

    public static void mark(ItemStack stack, String relicId) {
        if (stack == null || !ArmourFiles.isId(relicId)) {
            return;
        }
        NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound()
                : new NBTTagCompound();
        tag.setString(TAG, relicId);
        stack.setTagCompound(tag);
    }

    public static boolean takes(ArmourCatalogue catalogue, String relicId, String itemId) {
        NamedSet set = catalogue == null ? null : catalogue.set(relicId);
        if (set == null || !set.isRelic()) {
            return false;
        }
        for (ArmourSlot slot : ArmourSlot.values()) {
            if (set.items(slot).contains(itemId)) {
                return true;
            }
        }
        return false;
    }

    public static List<Piece> pieces(ArmourCatalogue catalogue, String written, Game game) {
        String text = written == null ? "" : written.trim();
        int slash = text.indexOf('/');
        String relicId = slash < 0 ? text : text.substring(0, slash);
        NamedSet set = catalogue == null ? null : catalogue.set(relicId);
        if (set == null || !set.isRelic()) {
            return Collections.<Piece>emptyList();
        }
        List<ArmourSlot> slots = new ArrayList<ArmourSlot>();
        if (slash < 0) {
            Collections.addAll(slots, ArmourSlot.values());
        } else {
            ArmourSlot slot = ArmourSlot.fromWord(text.substring(slash + 1));
            if (slot == null) {
                return Collections.<Piece>emptyList();
            }
            slots.add(slot);
        }
        List<Piece> pieces = new ArrayList<Piece>();
        for (ArmourSlot slot : slots) {
            for (String item : set.items(slot)) {
                if (game.hasItem(item)) {
                    pieces.add(new Piece(set, slot, item));
                    break;
                }
            }
        }
        return pieces;
    }

    public static boolean isWritten(String written) {
        String text = written == null ? "" : written.trim();
        int slash = text.indexOf('/');
        if (slash < 0) {
            return ArmourFiles.isId(text);
        }
        return ArmourFiles.isId(text.substring(0, slash))
                && ArmourSlot.fromWord(text.substring(slash + 1)) != null;
    }

    public static ItemStack make(String itemId, String relicId) {
        Object item = Item.itemRegistry.getObject(itemId);
        if (!(item instanceof Item)) {
            return null;
        }
        ItemStack stack = new ItemStack((Item) item, 1, 0);
        mark(stack, relicId);
        return stack;
    }

    public interface Game {
        boolean hasItem(String itemId);
    }

    public static final Game GAME = new Game() {
        @Override
        public boolean hasItem(String itemId) {
            return Item.itemRegistry.getObject(itemId) instanceof Item;
        }
    };

    public static final class Piece {
        private final NamedSet set;
        private final ArmourSlot slot;
        private final String itemId;

        Piece(NamedSet set, ArmourSlot slot, String itemId) {
            this.set = set;
            this.slot = slot;
            this.itemId = itemId;
        }

        public NamedSet getSet() {
            return this.set;
        }

        public ArmourSlot getSlot() {
            return this.slot;
        }

        public String getItemId() {
            return this.itemId;
        }
    }
}
