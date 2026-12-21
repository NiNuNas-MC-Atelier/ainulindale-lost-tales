package com.ninuna.losttales.compat.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Bounded, dropping the longest unused first, so a bot in many servers can't grow it forever.
final class DiscordGuildDirectory {
    static final int MAX_GUILDS = 256;
    static final int MAX_CHANNELS = 8192;
    static final int MAX_ROLES = 8192;
    static final int MAX_NAME_LENGTH = 32;
    static final int MAX_NICKNAMES = 4096;

    private final Map<String, String> guildNames = new ConcurrentHashMap<String, String>();
    private final Map<String, String> channelGuilds = new ConcurrentHashMap<String, String>();
    private final Map<String, String> channelNames = new ConcurrentHashMap<String, String>();
    private final Map<String, String> roleGuilds = new ConcurrentHashMap<String, String>();
    private final Map<String, String> roleNames = new ConcurrentHashMap<String, String>();
    private final Map<String, String> nicknames =
            new LinkedHashMap<String, String>(64, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                    return size() > MAX_NICKNAMES;
                }
            };

    void onEvent(String name, JsonObject data) {
        if (name == null || data == null) {
            return;
        }
        if ("GUILD_CREATE".equals(name) || "GUILD_UPDATE".equals(name)) {
            String guildId = string(data, "id");
            if (guildId.length() == 0) {
                return;
            }
            if (!data.has("unavailable") || !data.get("unavailable").isJsonPrimitive()
                    || !data.get("unavailable").getAsBoolean()) {
                putGuild(guildId, string(data, "name"));
            }
            if (data.has("channels") && data.get("channels").isJsonArray()) {
                for (JsonElement channel : data.getAsJsonArray("channels")) {
                    if (channel.isJsonObject()) {
                        putChannel(guildId, channel.getAsJsonObject());
                    }
                }
            }
            if (data.has("roles") && data.get("roles").isJsonArray()) {
                forgetRoles(guildId);
                for (JsonElement role : data.getAsJsonArray("roles")) {
                    if (role.isJsonObject()) {
                        putRole(guildId, role.getAsJsonObject());
                    }
                }
            }
        } else if ("GUILD_DELETE".equals(name)) {
            forgetGuild(string(data, "id"));
        } else if ("CHANNEL_CREATE".equals(name) || "CHANNEL_UPDATE".equals(name)) {
            putChannel(string(data, "guild_id"), data);
        } else if ("CHANNEL_DELETE".equals(name)) {
            String channelId = string(data, "id");
            this.channelGuilds.remove(channelId);
            this.channelNames.remove(channelId);
        } else if ("GUILD_ROLE_CREATE".equals(name) || "GUILD_ROLE_UPDATE".equals(name)) {
            putRole(string(data, "guild_id"), object(data, "role"));
        } else if ("GUILD_ROLE_DELETE".equals(name)) {
            String roleId = string(data, "role_id");
            if (string(data, "guild_id").equals(this.roleGuilds.get(roleId))) {
                this.roleGuilds.remove(roleId);
                this.roleNames.remove(roleId);
            }
        }
        noteNicknames(name, data);
    }

    private void noteNicknames(String name, JsonObject data) {
        String guildId = string(data, "guild_id");
        if ("MESSAGE_CREATE".equals(name) || "MESSAGE_UPDATE".equals(name)) {
            JsonObject member = object(data, "member");
            JsonObject author = object(data, "author");
            if (member != null && author != null) {
                noteNickname(guildId, string(author, "id"), string(member, "nick"));
            }
        } else if ("MESSAGE_REACTION_ADD".equals(name)) {
            JsonObject member = object(data, "member");
            if (member != null) {
                noteNickname(guildId, string(data, "user_id"), string(member, "nick"));
            }
        } else if ("GUILD_MEMBER_ADD".equals(name) || "GUILD_MEMBER_UPDATE".equals(name)) {
            noteNickname(guildId, string(object(data, "user"), "id"),
                    string(data, "nick"));
        } else if ("GUILD_MEMBERS_CHUNK".equals(name) || "GUILD_CREATE".equals(name)) {
            String server = "GUILD_CREATE".equals(name) ? string(data, "id") : guildId;
            if (data.has("members") && data.get("members").isJsonArray()) {
                for (JsonElement member : data.getAsJsonArray("members")) {
                    if (member.isJsonObject()) {
                        JsonObject entry = member.getAsJsonObject();
                        noteNickname(server, string(object(entry, "user"), "id"),
                                string(entry, "nick"));
                    }
                }
            }
        }
    }

    void noteNickname(String guildId, String userId, String nick) {
        if (guildId.length() == 0 || !DiscordChannelLinks.isSnowflake(userId)) {
            return;
        }
        String key = guildId + ':' + userId;
        String kept = DiscordMessageSanitizer.inboundName(nick);
        synchronized (this.nicknames) {
            if (kept.length() == 0) {
                this.nicknames.remove(key);
            } else {
                this.nicknames.put(key, kept);
            }
        }
    }

    String nameIn(String channelId, String userId, String fallback) {
        String guildId = channelId == null ? null : this.channelGuilds.get(channelId);
        if (guildId == null || userId == null) {
            return fallback;
        }
        synchronized (this.nicknames) {
            String nick = this.nicknames.get(guildId + ':' + userId);
            return nick == null ? fallback : nick;
        }
    }

    void noteChannel(String channelId, String guildId) {
        if (channelId != null && channelId.length() > 0 && guildId != null
                && guildId.length() > 0 && (this.channelGuilds.containsKey(channelId)
                        || this.channelGuilds.size() < MAX_CHANNELS)) {
            this.channelGuilds.put(channelId, guildId);
        }
    }

    String guildIdOfChannel(String channelId) {
        String guildId = channelId == null ? null : this.channelGuilds.get(channelId);
        return guildId == null ? "" : guildId;
    }

    String guildNameOfChannel(String channelId) {
        String guildId = channelId == null ? null : this.channelGuilds.get(channelId);
        String name = guildId == null ? null : this.guildNames.get(guildId);
        return name == null ? "" : name;
    }

    String channelName(String channelId) {
        String name = channelId == null ? null : this.channelNames.get(channelId);
        return name == null ? "" : name;
    }

    DiscordMessageSanitizer.Places placesIn(final String guildId) {
        if (guildId == null || guildId.length() == 0) {
            return DiscordMessageSanitizer.Places.NONE;
        }
        return new DiscordMessageSanitizer.Places() {
            @Override
            public String roleName(String roleId) {
                return roleNameIn(guildId, roleId);
            }

            @Override
            public String channelName(String channelId) {
                return guildId.equals(guildIdOfChannel(channelId))
                        ? DiscordGuildDirectory.this.channelName(channelId) : "";
            }
        };
    }

    String roleNameIn(String guildId, String roleId) {
        if (guildId == null || roleId == null || !guildId.equals(this.roleGuilds.get(roleId))) {
            return "";
        }
        String name = this.roleNames.get(roleId);
        return name == null ? "" : name;
    }

    void clear() {
        this.guildNames.clear();
        this.channelGuilds.clear();
        this.channelNames.clear();
        this.roleGuilds.clear();
        this.roleNames.clear();
        synchronized (this.nicknames) {
            this.nicknames.clear();
        }
    }

    private void putGuild(String guildId, String rawName) {
        String name = clean(rawName);
        if (name.length() > 0 && (this.guildNames.containsKey(guildId)
                || this.guildNames.size() < MAX_GUILDS)) {
            this.guildNames.put(guildId, name);
        }
    }

    private void putChannel(String guildId, JsonObject channel) {
        String channelId = string(channel, "id");
        if (channelId.length() == 0) {
            return;
        }
        noteChannel(channelId, guildId);
        String name = clean(string(channel, "name"));
        if (name.length() > 0 && (this.channelNames.containsKey(channelId)
                || this.channelNames.size() < MAX_CHANNELS)) {
            this.channelNames.put(channelId, name);
        }
    }

    private void putRole(String guildId, JsonObject role) {
        String roleId = string(role, "id");
        if (guildId.length() == 0 || roleId.length() == 0) {
            return;
        }
        String name = clean(string(role, "name"));
        if (name.length() > 0 && (this.roleNames.containsKey(roleId)
                || this.roleNames.size() < MAX_ROLES)) {
            this.roleGuilds.put(roleId, guildId);
            this.roleNames.put(roleId, name);
        }
    }

    private void forgetRoles(String guildId) {
        for (Map.Entry<String, String> entry : this.roleGuilds.entrySet()) {
            if (guildId.equals(entry.getValue())) {
                this.roleGuilds.remove(entry.getKey());
                this.roleNames.remove(entry.getKey());
            }
        }
    }

    private void forgetGuild(String guildId) {
        if (guildId.length() == 0) {
            return;
        }
        this.guildNames.remove(guildId);
        for (Map.Entry<String, String> entry : this.channelGuilds.entrySet()) {
            if (guildId.equals(entry.getValue())) {
                this.channelGuilds.remove(entry.getKey());
                this.channelNames.remove(entry.getKey());
            }
        }
        forgetRoles(guildId);
    }

    static String clean(String name) {
        String cleaned = DiscordMessageSanitizer.inboundName(name == null ? "" : name).trim();
        return cleaned.length() <= MAX_NAME_LENGTH ? cleaned
                : cleaned.substring(0, MAX_NAME_LENGTH).trim();
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object == null ? null : object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement value = parent == null ? null : parent.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }
}
