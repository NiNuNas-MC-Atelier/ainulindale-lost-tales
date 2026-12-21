package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.util.LostTalesLog;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.fellowship.LOTRFellowship;
import lotr.common.fellowship.LOTRFellowshipData;
import lotr.common.world.map.LOTRCustomWaypoint;
import net.minecraft.nbt.NBTTagCompound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// LOTR builds the copies members see from the waypoints of the character an account plays now. So
// copies for a character nobody plays are handed out here, from its saved waypoints. LOTR drops
// shares to a fellowship the account isn't in yet when it loads, so they're shared again once it's
// back (#expectReshares). Only copies handed out here are taken back here.
public final class LotrSharedWaypoints {

    public static final class Away {
        final UUID ownerId;
        final String characterName;
        final NBTTagCompound waypoints;

        public Away(UUID ownerId, String characterName, NBTTagCompound waypoints) {
            this.ownerId = ownerId;
            this.characterName = characterName == null ? "" : characterName;
            this.waypoints = waypoints;
        }
    }

    static final class Key {
        final UUID ownerId;
        final int id;

        Key(UUID ownerId, int id) {
            this.ownerId = ownerId;
            this.id = id;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key && ((Key) other).ownerId.equals(this.ownerId)
                    && ((Key) other).id == this.id;
        }

        @Override
        public int hashCode() {
            return 31 * this.ownerId.hashCode() + this.id;
        }
    }

    static final class Handed {
        final Set<UUID> recipients;
        final Set<Key> copies;

        Handed(Set<UUID> recipients, Set<Key> copies) {
            this.recipients = recipients;
            this.copies = copies;
        }
    }

    private static final Map<UUID, Handed> HANDED = new HashMap<UUID, Handed>();
    private static final Map<UUID, Map<Integer, Set<UUID>>> RESHARES =
            new HashMap<UUID, Map<Integer, Set<UUID>>>();

    private LotrSharedWaypoints() {}

    public static synchronized void clear() {
        HANDED.clear();
        RESHARES.clear();
    }

    static synchronized void expectReshares(UUID ownerId, Map<Integer, Set<UUID>> shares) {
        if (ownerId == null) {
            return;
        }
        if (shares == null || shares.isEmpty()) {
            RESHARES.remove(ownerId);
        } else {
            RESHARES.put(ownerId, new LinkedHashMap<Integer, Set<UUID>>(shares));
        }
    }

    public static synchronized void update(UUID mirrorId, List<Away> away) {
        if (mirrorId == null) {
            return;
        }
        try {
            LOTRFellowship fellowship = LOTRFellowshipData.getActiveFellowship(mirrorId);
            if (fellowship == null) {
                forget(mirrorId);
                return;
            }
            Set<UUID> recipients = new LinkedHashSet<UUID>();
            if (!LotrFellowshipMirror.heldForTheRecordIds().contains(mirrorId)) {
                for (UUID account : fellowship.getAllPlayerUUIDs()) {
                    if (LostTalesServerPlayers.findOnline(account) != null) {
                        recipients.add(account);
                    }
                }
            }
            for (UUID account : recipients) {
                reshare(account, fellowship);
            }
            Map<Key, LOTRCustomWaypoint> wanted = new LinkedHashMap<Key, LOTRCustomWaypoint>();
            Map<Key, String> names = new HashMap<Key, String>();
            for (Away character : away == null ? Collections.<Away>emptyList() : away) {
                if (character == null || character.ownerId == null) {
                    continue;
                }
                for (LOTRCustomWaypoint waypoint : LotrCustomWaypointStateAdapter
                        .sharedWith(character.waypoints, mirrorId)) {
                    Key key = new Key(character.ownerId, waypoint.getID());
                    // LOTR handles a waypoint its owner is sharing live.
                    if (!sharedLive(key, mirrorId)) {
                        wanted.put(key, waypoint);
                        names.put(key, character.characterName);
                    }
                }
            }
            for (UUID account : recipients) {
                LOTRPlayerData data = LOTRLevelData.getData(account);
                for (Map.Entry<Key, LOTRCustomWaypoint> entry : wanted.entrySet()) {
                    if (!account.equals(entry.getKey().ownerId)) {
                        hand(data, entry.getKey(), entry.getValue(),
                                names.get(entry.getKey()), mirrorId);
                    }
                }
            }
            Handed before = HANDED.get(mirrorId);
            if (before != null) {
                for (Key key : before.copies) {
                    if (!wanted.containsKey(key) && !sharedLive(key, mirrorId)) {
                        takeBack(before.recipients, key, mirrorId);
                        takeBack(recipients, key, mirrorId);
                    }
                }
                Set<UUID> gone = new HashSet<UUID>(before.recipients);
                gone.removeAll(recipients);
                for (Key key : before.copies) {
                    takeBack(gone, key, mirrorId);
                }
            }
            HANDED.put(mirrorId, new Handed(recipients, new HashSet<Key>(wanted.keySet())));
        } catch (RuntimeException failure) {
            LostTalesLog.warning("Could not hand out a fellowship's shared waypoints: %s",
                    failure.toString());
        } catch (LinkageError incompatible) {
            LostTalesLog.warning("Could not reach LOTR's shared waypoints: %s",
                    incompatible.toString());
        }
    }

    public static synchronized void forget(UUID mirrorId) {
        Handed handed = mirrorId == null ? null : HANDED.remove(mirrorId);
        if (handed == null) {
            return;
        }
        try {
            for (Key key : handed.copies) {
                if (!sharedLive(key, mirrorId)) {
                    takeBack(handed.recipients, key, mirrorId);
                }
            }
        } catch (RuntimeException failure) {
            LostTalesLog.warning("Could not take back a fellowship's shared waypoints: %s",
                    failure.toString());
        } catch (LinkageError incompatible) {
            LostTalesLog.warning("Could not reach LOTR's shared waypoints: %s",
                    incompatible.toString());
        }
    }

    private static void reshare(UUID account, LOTRFellowship fellowship) {
        Map<Integer, Set<UUID>> waiting = RESHARES.get(account);
        if (waiting == null) {
            return;
        }
        UUID mirrorId = fellowship.getFellowshipID();
        LOTRPlayerData data = LOTRLevelData.getData(account);
        for (Map.Entry<Integer, Set<UUID>> entry : new ArrayList<Map.Entry<Integer, Set<UUID>>>(
                waiting.entrySet())) {
            if (!entry.getValue().remove(mirrorId)) {
                continue;
            }
            LOTRCustomWaypoint waypoint = data.getCustomWaypointByID(entry.getKey().intValue());
            if (waypoint != null && !waypoint.hasSharedFellowship(mirrorId)) {
                data.customWaypointAddSharedFellowship(waypoint, fellowship);
            }
            if (entry.getValue().isEmpty()) {
                waiting.remove(entry.getKey());
            }
        }
        if (waiting.isEmpty()) {
            RESHARES.remove(account);
        }
    }

    private static void hand(LOTRPlayerData data, Key key, LOTRCustomWaypoint waypoint,
                             String characterName, UUID mirrorId) {
        LOTRCustomWaypoint held = data.getSharedCustomWaypointByID(key.ownerId, key.id);
        if (held != null && held.getCodeName().equals(waypoint.getCodeName())
                && held.getXCoord() == waypoint.getXCoord()
                && held.getZCoord() == waypoint.getZCoord()
                && characterName.equals(held.getSharingPlayerName())) {
            return;
        }
        LOTRCustomWaypoint copy = new LOTRCustomWaypoint(waypoint.getCodeName(),
                waypoint.getX(), waypoint.getY(), waypoint.getXCoord(),
                waypoint.getYCoordSaved(), waypoint.getZCoord(), waypoint.getID());
        copy.setSharingPlayerID(key.ownerId);
        if (characterName.length() > 0) {
            copy.setSharingPlayerName(characterName);
        }
        List<UUID> fellowships = new ArrayList<UUID>();
        fellowships.add(mirrorId);
        copy.setSharedFellowshipIDs(fellowships);
        data.addOrUpdateSharedCustomWaypoint(copy);
    }

    static boolean handedElsewhere(Map<UUID, Handed> handed, UUID account,
                                   Key key, UUID mirrorId) {
        for (Map.Entry<UUID, Handed> entry : handed.entrySet()) {
            if (!entry.getKey().equals(mirrorId)
                    && entry.getValue().recipients.contains(account)
                    && entry.getValue().copies.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sharedLive(Key key, UUID mirrorId) {
        LOTRCustomWaypoint live = LOTRLevelData.getData(key.ownerId).getCustomWaypointByID(key.id);
        return live != null && live.hasSharedFellowship(mirrorId);
    }

    // Offline accounts too, since a player who logged out may still hold a copy and LOTR would send
    // it again. An account another fellowship still gives the copy to keeps it.
    private static void takeBack(Set<UUID> accounts, Key key, UUID mirrorId) {
        LOTRCustomWaypoint live = null;
        boolean liveRead = false;
        for (UUID account : accounts) {
            if (account.equals(key.ownerId)
                    || handedElsewhere(HANDED, account, key, mirrorId)) {
                continue;
            }
            if (!liveRead) {
                live = LOTRLevelData.getData(key.ownerId)
                        .getCustomWaypointByID(key.id);
                liveRead = true;
            }
            if (live != null
                    && live.getPlayersInAllSharedFellowships().contains(account)) {
                continue;
            }
            LOTRPlayerData data = LOTRLevelData.getData(account);
            LOTRCustomWaypoint held = data.getSharedCustomWaypointByID(key.ownerId, key.id);
            if (held != null) {
                data.removeSharedCustomWaypoint(held);
            }
        }
    }
}
