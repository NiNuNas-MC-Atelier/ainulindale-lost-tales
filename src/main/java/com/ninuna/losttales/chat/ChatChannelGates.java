package com.ninuna.losttales.chat;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// A gate naming an unknown role stays closed, so a typo can't open a staff channel.
public final class ChatChannelGates {

    public static final class Gate {
        private final Set<String> readRoles;
        private final Set<String> sendRoles;
        private final boolean readClosed;
        private final boolean sendClosed;

        public Gate(Set<String> readRoles, Set<String> sendRoles) {
            this(readRoles, sendRoles, false, false);
        }

        public Gate(Set<String> readRoles, Set<String> sendRoles,
                    boolean readClosed, boolean sendClosed) {
            this.readRoles = Collections.unmodifiableSet(new HashSet<String>(
                    readRoles == null ? Collections.<String>emptySet() : readRoles));
            this.sendRoles = Collections.unmodifiableSet(new HashSet<String>(
                    sendRoles == null ? Collections.<String>emptySet() : sendRoles));
            this.readClosed = readClosed;
            this.sendClosed = sendClosed;
        }

        public Set<String> getReadRoles() {
            return this.readRoles;
        }

        public Set<String> getSendRoles() {
            return this.sendRoles;
        }

        public boolean isReadClosed() {
            return this.readClosed;
        }

        boolean asksAnything() {
            return this.readClosed || this.sendClosed
                    || !this.readRoles.isEmpty() || !this.sendRoles.isEmpty();
        }
    }

    private static final Gate OPEN = new Gate(null, null);
    private static volatile ChatChannelGates current = defaults();

    private final Map<String, Gate> gates;

    private ChatChannelGates(Map<String, Gate> gates) {
        this.gates = Collections.unmodifiableMap(new HashMap<String, Gate>(gates));
    }

    public static ChatChannelGates current() {
        return current;
    }

    public static void install(ChatChannelGates gates) {
        current = gates == null ? defaults() : gates;
    }

    public static ChatChannelGates defaults() {
        return of(Collections.<ChatChannel, Gate>emptyMap());
    }

    public static ChatChannelGates of(Map<ChatChannel, Gate> configured) {
        Map<String, Gate> gates = new HashMap<String, Gate>();
        if (configured != null) {
            for (Map.Entry<ChatChannel, Gate> entry : configured.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    gates.put(entry.getKey().getId(), entry.getValue());
                }
            }
        }
        return new ChatChannelGates(gates);
    }

    public Gate gateOf(ChatChannel channel) {
        Gate gate = channel == null ? null : this.gates.get(channel.getId());
        return gate == null ? OPEN : gate;
    }

    public boolean canRead(int roleMask, ChatChannel channel) {
        Gate gate = gateOf(channel);
        return !gate.readClosed && holdsAny(roleMask, gate.readRoles);
    }

    public boolean canSend(int roleMask, ChatChannel channel) {
        Gate gate = gateOf(channel);
        return !gate.sendClosed && holdsAny(roleMask, gate.sendRoles);
    }

    public boolean isGated(ChatChannel channel) {
        return gateOf(channel).asksAnything();
    }

    public boolean hasEntry(ChatChannel channel) {
        return channel != null && this.gates.containsKey(channel.getId());
    }

    private static boolean holdsAny(int roleMask, Set<String> roleIds) {
        if (roleIds.isEmpty()) {
            return true;
        }
        for (String id : roleIds) {
            ChatAccountRole role = ChatRoleCatalog.server().byId(id);
            if (role != null && (roleMask & role.bit()) != 0) {
                return true;
            }
        }
        return false;
    }
}
