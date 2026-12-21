package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ChatRoleCatalog {

    public static final int MAX_ROLES = 32;
    private static final int FIRST_CONFIG_BIT = 1;

    private static volatile ChatRoleCatalog current = builtIn();
    // Kept apart from current, since an integrated server shares the JVM with its client.
    private static volatile ChatRoleCatalog server = builtIn();

    private final List<ChatAccountRole> roles;
    private final Map<String, ChatAccountRole> byId;
    private final Map<String, Set<UUID>> members;
    private final Map<String, Set<UUID>> characterMembers;
    private final int knownMask;

    private ChatRoleCatalog(List<ChatAccountRole> ordered, Map<String, Set<UUID>> members,
                            Map<String, Set<UUID>> characterMembers) {
        this.roles = Collections.unmodifiableList(new ArrayList<ChatAccountRole>(ordered));
        Map<String, ChatAccountRole> ids = new HashMap<String, ChatAccountRole>();
        int mask = 0;
        for (ChatAccountRole role : ordered) {
            ids.put(role.getId(), role);
            mask |= role.bit();
        }
        this.byId = Collections.unmodifiableMap(ids);
        this.members = copyOf(members);
        this.characterMembers = copyOf(characterMembers);
        this.knownMask = mask;
    }

    private static Map<String, Set<UUID>> copyOf(Map<String, Set<UUID>> assignments) {
        Map<String, Set<UUID>> copied = new HashMap<String, Set<UUID>>();
        if (assignments != null) {
            for (Map.Entry<String, Set<UUID>> entry : assignments.entrySet()) {
                copied.put(entry.getKey(), Collections.unmodifiableSet(
                        new HashSet<UUID>(entry.getValue())));
            }
        }
        return Collections.unmodifiableMap(copied);
    }

    public static ChatRoleCatalog current() {
        return current;
    }

    public static void install(ChatRoleCatalog catalog) {
        current = catalog == null ? builtIn() : catalog;
    }

    public static void installServer(ChatRoleCatalog catalog) {
        server = catalog == null ? builtIn() : catalog;
        current = server;
    }

    public static ChatRoleCatalog server() {
        return server;
    }

    public static void resetToBuiltIn() {
        current = builtIn();
    }

    public String signature() {
        StringBuilder signature = new StringBuilder();
        for (ChatAccountRole role : this.roles) {
            signature.append(role.getId()).append(':').append(role.getBitIndex()).append(';');
        }
        return signature.toString();
    }

    public static ChatRoleCatalog builtIn() {
        return of(null, null, null);
    }

    public static ChatRoleCatalog of(List<ChatAccountRole> configRoles,
                                     Map<String, Set<UUID>> members,
                                     Map<String, Set<UUID>> characterMembers) {
        List<ChatAccountRole> ordered = new ArrayList<ChatAccountRole>();
        ordered.add(ChatAccountRole.TEAM);
        Set<String> ids = new HashSet<String>();
        ids.add(ChatAccountRole.TEAM_ID);
        int bit = FIRST_CONFIG_BIT;
        for (ChatAccountRole role : configRoles == null
                ? Collections.<ChatAccountRole>emptyList() : configRoles) {
            if (role == null || role.getId().length() == 0 || !ids.add(role.getId())
                    || bit >= MAX_ROLES) {
                continue;
            }
            ordered.add(role.withBit(bit++));
        }
        return new ChatRoleCatalog(sortedByRank(ordered), members, characterMembers);
    }

    public static ChatRoleCatalog fromWire(List<ChatAccountRole> roles) {
        List<ChatAccountRole> accepted = new ArrayList<ChatAccountRole>();
        Set<String> ids = new HashSet<String>();
        int bits = 0;
        for (ChatAccountRole role : roles) {
            if (role == null || role.isNone() || role.bit() == 0
                    || (bits & role.bit()) != 0 || !ids.add(role.getId())) {
                continue;
            }
            bits |= role.bit();
            accepted.add(role);
        }
        return new ChatRoleCatalog(sortedByRank(accepted), null, null);
    }

    private static List<ChatAccountRole> sortedByRank(List<ChatAccountRole> roles) {
        List<ChatAccountRole> sorted = new ArrayList<ChatAccountRole>(roles);
        Collections.sort(sorted, new Comparator<ChatAccountRole>() {
            @Override
            public int compare(ChatAccountRole left, ChatAccountRole right) {
                if (left.getRank() != right.getRank()) {
                    return left.getRank() < right.getRank() ? -1 : 1;
                }
                return left.getBitIndex() - right.getBitIndex();
            }
        });
        return sorted;
    }

    public List<ChatAccountRole> roles() {
        return this.roles;
    }

    public ChatAccountRole byId(String id) {
        return id == null ? null : this.byId.get(id.trim().toLowerCase(Locale.ROOT));
    }

    public int knownMask() {
        return this.knownMask;
    }

    public Set<UUID> membersOf(String roleId) {
        Set<UUID> assigned = roleId == null ? null
                : this.members.get(roleId.trim().toLowerCase(Locale.ROOT));
        return assigned == null ? Collections.<UUID>emptySet() : assigned;
    }

    public Set<UUID> characterMembersOf(String roleId) {
        Set<UUID> assigned = roleId == null ? null
                : this.characterMembers.get(roleId.trim().toLowerCase(Locale.ROOT));
        return assigned == null ? Collections.<UUID>emptySet() : assigned;
    }
}
