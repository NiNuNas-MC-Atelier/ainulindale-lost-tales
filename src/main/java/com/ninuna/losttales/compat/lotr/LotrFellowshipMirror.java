package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.fellowship.model.FellowshipIcon;
import com.ninuna.losttales.util.LostTalesLog;
import lotr.common.LOTRLevelData;
import lotr.common.fellowship.LOTRFellowship;
import lotr.common.fellowship.LOTRFellowshipData;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Each of our fellowships keeps a LOTR fellowship in step, which handles the harm rules and shared
// waypoints and banners. Its map locations setting stays off. It's changed through its own methods,
// not the player data ones, so LOTR sends no notices. An owner who only holds it for the record
// takes no part in its waypoints.
public final class LotrFellowshipMirror {
    private static boolean warned;
    // Read on the network thread by LOTR's share request.
    private static final Set<UUID> HELD_FOR_THE_RECORD =
            Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());

    private LotrFellowshipMirror() {}

    public static void clear() {
        HELD_FOR_THE_RECORD.clear();
    }

    static Set<UUID> heldForTheRecordIds() {
        return Collections.unmodifiableSet(HELD_FOR_THE_RECORD);
    }

    public static final class Shape {
        final String name;
        final FellowshipIcon icon;
        final boolean noFighting;
        final boolean noHiredHarm;
        final UUID owner;
        final boolean ownerPlays;
        final List<UUID> members;
        final Set<UUID> admins;

        public Shape(String name, FellowshipIcon icon, boolean noFighting,
                     boolean noHiredHarm, UUID owner, boolean ownerPlays,
                     List<UUID> members, Set<UUID> admins) {
            if (name == null || owner == null) {
                throw new IllegalArgumentException("a mirror needs a name and an owner");
            }
            this.name = name;
            this.icon = icon;
            this.noFighting = noFighting;
            this.noHiredHarm = noHiredHarm;
            this.owner = owner;
            this.ownerPlays = ownerPlays;
            List<UUID> others = new ArrayList<UUID>();
            if (members != null) {
                for (UUID member : members) {
                    if (member != null && !member.equals(owner) && !others.contains(member)) {
                        others.add(member);
                    }
                }
            }
            this.members = Collections.unmodifiableList(others);
            Set<UUID> guides = new LinkedHashSet<UUID>();
            if (admins != null) {
                for (UUID admin : admins) {
                    if (others.contains(admin)) {
                        guides.add(admin);
                    }
                }
            }
            this.admins = Collections.unmodifiableSet(guides);
        }
    }

    public static boolean isReady() {
        try {
            return !LOTRFellowshipData.needsLoad && !LOTRLevelData.needsLoad;
        } catch (LinkageError error) {
            warn(error);
            return false;
        }
    }

    // Makes a new one where mirrorId names none or one that ended. Null while LOTR can't be
    // reached.
    public static UUID apply(UUID mirrorId, Shape shape) {
        try {
            LOTRFellowship fellowship = mirrorId == null ? null
                    : LOTRFellowshipData.getActiveFellowship(mirrorId);
            if (fellowship == null) {
                fellowship = new LOTRFellowship(shape.owner, shape.name);
                fellowship.createAndRegister();
            }
            if (!shape.owner.equals(fellowship.getOwner())) {
                fellowship.setOwner(shape.owner);
            }
            for (UUID member : new ArrayList<UUID>(fellowship.getMemberUUIDs())) {
                if (!shape.members.contains(member)) {
                    fellowship.removeMember(member);
                }
            }
            for (UUID member : shape.members) {
                if (!fellowship.hasMember(member)) {
                    fellowship.addMember(member);
                }
            }
            for (UUID member : new ArrayList<UUID>(fellowship.getMemberUUIDs())) {
                boolean admin = shape.admins.contains(member);
                if (fellowship.isAdmin(member) != admin) {
                    fellowship.setAdmin(member, admin);
                }
            }
            if (!shape.name.equals(fellowship.getName())) {
                fellowship.setName(shape.name);
            }
            if (!isIcon(fellowship.getIcon(), shape.icon)) {
                fellowship.setIcon(stackOf(shape.icon));
            }
            if (fellowship.getPreventPVP() != shape.noFighting) {
                fellowship.setPreventPVP(shape.noFighting);
            }
            if (fellowship.getPreventHiredFriendlyFire() != shape.noHiredHarm) {
                fellowship.setPreventHiredFriendlyFire(shape.noHiredHarm);
            }
            if (fellowship.getShowMapLocations()) {
                fellowship.setShowMapLocations(false);
            }
            if (shape.ownerPlays) {
                HELD_FOR_THE_RECORD.remove(fellowship.getFellowshipID());
            } else {
                HELD_FOR_THE_RECORD.add(fellowship.getFellowshipID());
            }
            return fellowship.getFellowshipID();
        } catch (RuntimeException failure) {
            warn(failure);
            return null;
        } catch (LinkageError error) {
            warn(error);
            return null;
        }
    }

    public static boolean end(UUID mirrorId) {
        try {
            LOTRFellowship fellowship = mirrorId == null ? null
                    : LOTRFellowshipData.getActiveFellowship(mirrorId);
            if (fellowship != null) {
                UUID owner = fellowship.getOwner();
                fellowship.setDisbandedAndRemoveAllMembers();
                LOTRLevelData.getData(owner).removeFellowship(fellowship);
            }
            HELD_FOR_THE_RECORD.remove(mirrorId);
            return true;
        } catch (RuntimeException failure) {
            warn(failure);
            return false;
        } catch (LinkageError error) {
            warn(error);
            return false;
        }
    }

    private static boolean isIcon(ItemStack stack, FellowshipIcon icon) {
        if (stack == null || stack.getItem() == null) {
            return icon == null;
        }
        Object name = Item.itemRegistry.getNameForObject(stack.getItem());
        return icon != null && icon.getItemName().equals(String.valueOf(name))
                && icon.getDamage() == stack.getItemDamage();
    }

    private static ItemStack stackOf(FellowshipIcon icon) {
        Object item = icon == null ? null : Item.itemRegistry.getObject(icon.getItemName());
        return item instanceof Item ? new ItemStack((Item)item, 1, icon.getDamage()) : null;
    }

    private static void warn(Throwable failure) {
        if (!warned) {
            warned = true;
            LostTalesLog.warning("Could not keep LOTR's fellowship in step with ours: %s",
                    failure.toString());
        }
    }
}
