package com.ninuna.losttales.accessory;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

// Server and client each keep their own list, swapped whole, so any thread sees a full one.
public final class AccessoryCompatibilityRegistry {

    private static final AccessoryCompatibilityRegistry SERVER =
            new AccessoryCompatibilityRegistry();
    private static final AccessoryCompatibilityRegistry CLIENT =
            new AccessoryCompatibilityRegistry();

    private volatile AccessoryCatalogue catalogue = AccessoryCatalogue.EMPTY;

    private AccessoryCompatibilityRegistry() {}

    public static AccessoryCompatibilityRegistry server() {
        return SERVER;
    }

    public static AccessoryCompatibilityRegistry client() {
        return CLIENT;
    }

    public static AccessoryCompatibilityRegistry of(World world) {
        return world != null && world.isRemote ? CLIENT : SERVER;
    }

    public void set(AccessoryCatalogue catalogue) {
        this.catalogue = catalogue == null ? AccessoryCatalogue.EMPTY : catalogue;
    }

    public AccessoryCatalogue getCatalogue() {
        return this.catalogue;
    }

    public AccessoryDefinition find(AccessorySlotType slotType, ItemStack stack) {
        if (slotType == null || stack == null || stack.getItem() == null) {
            return null;
        }
        Object name = Item.itemRegistry.getNameForObject(stack.getItem());
        return name == null ? null : this.catalogue.find(slotType, name.toString());
    }

    public boolean isCompatible(AccessorySlotType slotType, ItemStack stack) {
        return find(slotType, stack) != null;
    }

    public AccessoryDefinition getDefinition(String id) {
        return id == null || id.length() == 0 ? null : this.catalogue.byId(id);
    }
}
