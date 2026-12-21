package com.ninuna.losttales.compat.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ninuna.losttales.chat.ChatPresence;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Anything that can't be read counts against the member, so nobody is listed in a channel they may
// not see. Bots are never listed.
public final class DiscordMemberDirectory implements DiscordMemberStatuses.Source {
    static final int MAX_GUILDS = 8;
    static final int MAX_MEMBERS_PER_GUILD = 2500;
    static final int MAX_ROLES = 250;
    static final int MAX_OVERWRITES = 512;
    static final long VIEW_CHANNEL = 1L << 10;
    static final long ADMINISTRATOR = 1L << 3;
    static final long MAX_RETRY_MILLIS = 60000L;
    static final int CUSTOM_STATUS = 4;

    public static final class Seen {
        public final String userId;
        public final String name;
        public final String guildId;
        public final String guildName;
        public final ChatPresence status;

        Seen(String userId, String name, String guildId, String guildName,
             ChatPresence status) {
            this.userId = userId;
            this.name = name;
            this.guildId = guildId;
            this.guildName = guildName;
            this.status = status;
        }
    }

    private static final class Member {
        final String name;
        final List<String> roles;

        Member(String name, List<String> roles) {
            this.name = name;
            this.roles = roles;
        }
    }

    static final class Overwrite {
        final long allow;
        final long deny;

        Overwrite(long allow, long deny) {
            this.allow = allow;
            this.deny = deny;
        }
    }

    static final class Rules {
        final Overwrite everyone;
        final Map<String, Overwrite> roles;
        final Map<String, Overwrite> members;

        Rules(Overwrite everyone, Map<String, Overwrite> roles,
              Map<String, Overwrite> members) {
            this.everyone = everyone;
            this.roles = roles;
            this.members = members;
        }
    }

    private static final class Guild {
        final String id;
        String name = "";
        String ownerId = "";
        final Map<String, Long> roles = new HashMap<String, Long>();
        final Map<String, Rules> channels = new HashMap<String, Rules>();
        final Map<String, Member> members = new HashMap<String, Member>();
        boolean overflowed;
        long retryAt;
        final Map<String, Set<String>> seeing = new HashMap<String, Set<String>>();

        Guild(String id) {
            this.id = id;
        }
    }

    private final Set<String> watched = new HashSet<String>();
    private final Map<String, Guild> guilds = new LinkedHashMap<String, Guild>();
    private final Map<String, ChatPresence> statuses = new HashMap<String, ChatPresence>();
    private final Map<String, String> lines = new HashMap<String, String>();
    private final Set<String> changedStatuses = new LinkedHashSet<String>();
    private final List<String> overflowed = new ArrayList<String>();
    private boolean listsChanged;
    private boolean seeingChanged;

    synchronized void watch(Collection<String> channelIds) {
        clear();
        if (channelIds != null) {
            for (String id : channelIds) {
                if (DiscordChannelLinks.isSnowflake(id)) {
                    this.watched.add(id);
                }
            }
        }
    }

    synchronized void clear() {
        this.watched.clear();
        this.guilds.clear();
        this.statuses.clear();
        this.lines.clear();
        this.changedStatuses.clear();
        this.overflowed.clear();
        this.listsChanged = false;
        this.seeingChanged = false;
    }

    synchronized boolean onEvent(String name, JsonObject data, long now) {
        if (name == null || data == null || this.watched.isEmpty()) {
            return false;
        }
        if ("GUILD_CREATE".equals(name)) {
            return onGuild(data, true);
        }
        if ("RATE_LIMITED".equals(name)) {
            onRateLimited(data, now);
            return false;
        }
        Guild guild = this.guilds.get(string(data, "guild_id"));
        if ("GUILD_UPDATE".equals(name)) {
            onGuild(data, false);
        } else if ("GUILD_DELETE".equals(name)) {
            if (!bool(data, "unavailable")) {
                forgetGuild(string(data, "id"));
            }
        } else if (guild == null) {
            return false;
        } else if ("GUILD_ROLE_CREATE".equals(name) || "GUILD_ROLE_UPDATE".equals(name)) {
            JsonObject role = object(data, "role");
            if (role != null) {
                putRole(guild, role);
                changed(guild);
            }
        } else if ("GUILD_ROLE_DELETE".equals(name)) {
            if (guild.roles.remove(string(data, "role_id")) != null) {
                changed(guild);
            }
        } else if ("CHANNEL_CREATE".equals(name) || "CHANNEL_UPDATE".equals(name)) {
            if (putChannel(guild, data)) {
                changed(guild);
            }
        } else if ("CHANNEL_DELETE".equals(name)) {
            if (guild.channels.remove(string(data, "id")) != null) {
                changed(guild);
            }
        } else if ("GUILD_MEMBER_ADD".equals(name) || "GUILD_MEMBER_UPDATE".equals(name)) {
            putMember(guild, data);
        } else if ("GUILD_MEMBER_REMOVE".equals(name)) {
            removeMember(guild, string(object(data, "user"), "id"));
        } else if ("GUILD_MEMBERS_CHUNK".equals(name)) {
            for (JsonObject member : objects(data, "members")) {
                putMember(guild, member);
            }
            for (JsonObject presence : objects(data, "presences")) {
                putStatus(guild, presence);
            }
        } else if ("PRESENCE_UPDATE".equals(name)) {
            putStatus(guild, data);
        }
        return false;
    }

    static final long ASK_AGAIN_MILLIS = 5000L;

    synchronized void askAgainLater(String guildId, long now) {
        Guild guild = this.guilds.get(guildId);
        if (guild != null && guild.retryAt == 0L) {
            guild.retryAt = now + ASK_AGAIN_MILLIS;
        }
    }

    synchronized List<String> dueRequests(long now) {
        List<String> due = new ArrayList<String>();
        for (Guild guild : this.guilds.values()) {
            if (guild.retryAt != 0L && now >= guild.retryAt) {
                guild.retryAt = 0L;
                due.add(guild.id);
            }
        }
        return due;
    }

    synchronized boolean takeListsChanged() {
        boolean was = this.listsChanged;
        this.listsChanged = false;
        return was;
    }

    synchronized boolean takeSeeingChanged() {
        boolean was = this.seeingChanged;
        this.seeingChanged = false;
        return was;
    }

    synchronized List<String> takeOverflowed() {
        List<String> taken = new ArrayList<String>(this.overflowed);
        this.overflowed.clear();
        return taken;
    }

    synchronized Set<String> takeChangedStatuses() {
        Set<String> taken = new LinkedHashSet<String>(this.changedStatuses);
        this.changedStatuses.clear();
        return taken;
    }

    @Override
    public synchronized ChatPresence statusOf(String userId) {
        return userId == null ? null : this.statuses.get(userId);
    }

    @Override
    public synchronized String lineOf(String userId) {
        String line = userId == null ? null : this.lines.get(userId);
        return line == null ? "" : line;
    }

    synchronized List<Seen> seeing(List<String> channelIds) {
        List<Seen> seen = new ArrayList<Seen>();
        Set<String> listed = new HashSet<String>();
        for (String channelId : channelIds) {
            Guild guild = guildOf(channelId);
            if (guild == null) {
                continue;
            }
            for (String userId : seeingChannel(guild, channelId)) {
                if (listed.add(userId)) {
                    seen.add(new Seen(userId, guild.members.get(userId).name, guild.id,
                            guild.name, this.statuses.get(userId)));
                }
            }
        }
        return seen;
    }

    @Override
    public synchronized Set<String> usersSeeing(List<String> channelIds) {
        Set<String> users = new HashSet<String>();
        for (String channelId : channelIds) {
            Guild guild = guildOf(channelId);
            if (guild != null) {
                users.addAll(seeingChannel(guild, channelId));
            }
        }
        return users;
    }

    static boolean canSee(String guildId, String ownerId, Map<String, Long> roles,
                          Rules rules, String userId, List<String> memberRoles) {
        if (userId.equals(ownerId)) {
            return true;
        }
        Long everyone = roles.get(guildId);
        long permissions = everyone == null ? 0L : everyone.longValue();
        for (String role : memberRoles) {
            Long granted = roles.get(role);
            if (granted != null) {
                permissions |= granted.longValue();
            }
        }
        if ((permissions & ADMINISTRATOR) != 0L) {
            return true;
        }
        if (rules.everyone != null) {
            permissions = (permissions & ~rules.everyone.deny) | rules.everyone.allow;
        }
        long allow = 0L;
        long deny = 0L;
        for (String role : memberRoles) {
            Overwrite overwrite = rules.roles.get(role);
            if (overwrite != null) {
                allow |= overwrite.allow;
                deny |= overwrite.deny;
            }
        }
        permissions = (permissions & ~deny) | allow;
        Overwrite own = rules.members.get(userId);
        if (own != null) {
            permissions = (permissions & ~own.deny) | own.allow;
        }
        return (permissions & VIEW_CHANNEL) != 0L;
    }

    private static Set<String> seeingChannel(Guild guild, String channelId) {
        Set<String> known = guild.seeing.get(channelId);
        if (known != null) {
            return known;
        }
        Rules rules = guild.channels.get(channelId);
        Set<String> seeing = new LinkedHashSet<String>();
        for (Map.Entry<String, Member> entry : guild.members.entrySet()) {
            if (canSee(guild.id, guild.ownerId, guild.roles, rules, entry.getKey(),
                    entry.getValue().roles)) {
                seeing.add(entry.getKey());
            }
        }
        known = Collections.unmodifiableSet(seeing);
        guild.seeing.put(channelId, known);
        return known;
    }

    private Guild guildOf(String channelId) {
        for (Guild guild : this.guilds.values()) {
            if (guild.channels.containsKey(channelId)) {
                return guild;
            }
        }
        return null;
    }

    private boolean onGuild(JsonObject data, boolean created) {
        String guildId = string(data, "id");
        if (guildId.length() == 0 || bool(data, "unavailable")) {
            return false;
        }
        Guild guild = this.guilds.get(guildId);
        if (guild == null) {
            if (!created || this.guilds.size() >= MAX_GUILDS || !holdsWatched(data)) {
                return false;
            }
            guild = new Guild(guildId);
            this.guilds.put(guildId, guild);
        }
        if (data.has("name")) {
            guild.name = DiscordGuildDirectory.clean(string(data, "name"));
        }
        if (data.has("owner_id")) {
            guild.ownerId = string(data, "owner_id");
        }
        if (data.has("roles")) {
            guild.roles.clear();
            for (JsonObject role : objects(data, "roles")) {
                putRole(guild, role);
            }
        }
        for (JsonObject channel : objects(data, "channels")) {
            putChannel(guild, channel);
        }
        boolean partial = false;
        if (created) {
            Set<String> before = new HashSet<String>(guild.members.keySet());
            guild.members.clear();
            List<JsonObject> members = objects(data, "members");
            for (JsonObject member : members) {
                putMember(guild, member);
            }
            Set<String> online = new HashSet<String>();
            for (JsonObject presence : objects(data, "presences")) {
                online.add(string(object(presence, "user"), "id"));
                putStatus(guild, presence);
            }
            for (String userId : guild.members.keySet()) {
                if (!online.contains(userId)) {
                    setStatus(userId, null);
                }
            }
            for (String userId : before) {
                if (!listedAnywhere(userId)) {
                    setStatus(userId, null);
                }
            }
            partial = bool(data, "large")
                    || integer(data, "member_count") > members.size();
        }
        changed(guild);
        return partial;
    }

    private boolean holdsWatched(JsonObject data) {
        for (JsonObject channel : objects(data, "channels")) {
            if (this.watched.contains(string(channel, "id"))) {
                return true;
            }
        }
        return false;
    }

    private void forgetGuild(String guildId) {
        Guild gone = this.guilds.remove(guildId);
        if (gone == null) {
            return;
        }
        for (String userId : gone.members.keySet()) {
            if (!listedAnywhere(userId)) {
                setStatus(userId, null);
            }
        }
        this.listsChanged = true;
        this.seeingChanged = true;
    }

    private static void putRole(Guild guild, JsonObject role) {
        String id = string(role, "id");
        if (id.length() > 0
                && (guild.roles.containsKey(id) || guild.roles.size() < MAX_ROLES)) {
            guild.roles.put(id, Long.valueOf(bits(string(role, "permissions"), 0L)));
        }
    }

    private boolean putChannel(Guild guild, JsonObject channel) {
        String channelId = string(channel, "id");
        if (!this.watched.contains(channelId)) {
            return false;
        }
        Overwrite everyone = null;
        Map<String, Overwrite> roles = new HashMap<String, Overwrite>();
        Map<String, Overwrite> members = new HashMap<String, Overwrite>();
        List<JsonObject> overwrites = objects(channel, "permission_overwrites");
        for (JsonObject entry : overwrites.subList(0,
                Math.min(MAX_OVERWRITES, overwrites.size()))) {
            String id = string(entry, "id");
            Overwrite overwrite = new Overwrite(bits(string(entry, "allow"), 0L),
                    bits(string(entry, "deny"), -1L));
            if (integer(entry, "type") == 1) {
                members.put(id, overwrite);
            } else if (id.equals(guild.id)) {
                everyone = overwrite;
            } else {
                roles.put(id, overwrite);
            }
        }
        guild.channels.put(channelId, new Rules(everyone, roles, members));
        return true;
    }

    private void putMember(Guild guild, JsonObject member) {
        JsonObject user = object(member, "user");
        String userId = string(user, "id");
        if (!DiscordChannelLinks.isSnowflake(userId) || bool(user, "bot")) {
            return;
        }
        String name = DiscordMessageSanitizer.inboundName(DiscordJson.memberName(member, user));
        if (name.length() == 0) {
            removeMember(guild, userId);
            return;
        }
        if (!guild.members.containsKey(userId)
                && guild.members.size() >= MAX_MEMBERS_PER_GUILD) {
            if (!guild.overflowed) {
                guild.overflowed = true;
                this.overflowed.add(guild.name);
            }
            return;
        }
        List<String> roles = new ArrayList<String>();
        for (JsonElement role : array(member, "roles")) {
            if (role.isJsonPrimitive() && roles.size() < MAX_ROLES) {
                roles.add(role.getAsString());
            }
        }
        guild.members.put(userId, new Member(name, roles));
        changed(guild);
    }

    private void removeMember(Guild guild, String userId) {
        if (guild.members.remove(userId) != null) {
            if (!listedAnywhere(userId)) {
                setStatus(userId, null);
            }
            changed(guild);
        }
    }

    private boolean listedAnywhere(String userId) {
        for (Guild guild : this.guilds.values()) {
            if (guild.members.containsKey(userId)) {
                return true;
            }
        }
        return false;
    }

    private void putStatus(Guild guild, JsonObject presence) {
        String userId = string(object(presence, "user"), "id");
        if (guild.members.containsKey(userId)) {
            setStatus(userId, presenceOf(string(presence, "status")),
                    customStatusOf(presence));
        }
    }

    private void setStatus(String userId, ChatPresence status) {
        setStatus(userId, status, "");
    }

    private void setStatus(String userId, ChatPresence status, String line) {
        ChatPresence was = status == null ? this.statuses.remove(userId)
                : this.statuses.put(userId, status);
        String kept = status == null || line == null ? "" : line;
        String wasLine = kept.length() == 0 ? this.lines.remove(userId)
                : this.lines.put(userId, kept);
        if (was != status || !kept.equals(wasLine == null ? "" : wasLine)) {
            this.changedStatuses.add(userId);
        }
        if ((was == null) != (status == null)) {
            this.listsChanged = true;
        }
    }

    static String customStatusOf(JsonObject presence) {
        for (JsonObject activity : objects(presence, "activities")) {
            if (integer(activity, "type") == CUSTOM_STATUS) {
                JsonObject emoji = object(activity, "emoji");
                return DiscordMessageSanitizer.inboundStatusLine(
                        string(activity, "state"), string(emoji, "name"),
                        string(emoji, "id").length() > 0);
            }
        }
        return "";
    }

    static ChatPresence presenceOf(String discordStatus) {
        if ("online".equals(discordStatus)) {
            return ChatPresence.ONLINE;
        }
        if ("idle".equals(discordStatus)) {
            return ChatPresence.AWAY;
        }
        return "dnd".equals(discordStatus) ? ChatPresence.DO_NOT_DISTURB : null;
    }

    private void onRateLimited(JsonObject data, long now) {
        if (integer(data, "opcode") != 8) {
            return;
        }
        Guild guild = this.guilds.get(string(object(data, "meta"), "guild_id"));
        if (guild == null) {
            return;
        }
        double seconds;
        try {
            JsonElement value = data.get("retry_after");
            seconds = value != null && value.isJsonPrimitive() ? value.getAsDouble() : 0.0D;
        } catch (RuntimeException unreadable) {
            seconds = 0.0D;
        }
        long wait = seconds >= 0.0D && seconds <= MAX_RETRY_MILLIS / 1000.0D
                ? (long)Math.ceil(Math.max(1.0D, seconds) * 1000.0D) : MAX_RETRY_MILLIS;
        guild.retryAt = now + wait;
    }

    private void changed(Guild guild) {
        guild.seeing.clear();
        this.listsChanged = true;
        this.seeingChanged = true;
    }

    static long bits(String text, long unreadable) {
        if (text == null || text.length() == 0 || text.length() > 20) {
            return unreadable;
        }
        try {
            return Long.parseUnsignedLong(text);
        } catch (NumberFormatException notANumber) {
            return unreadable;
        }
    }

    private static List<JsonObject> objects(JsonObject parent, String key) {
        List<JsonObject> found = new ArrayList<JsonObject>();
        for (JsonElement element : array(parent, key)) {
            if (element.isJsonObject()) {
                found.add(element.getAsJsonObject());
            }
        }
        return found;
    }

    private static Iterable<JsonElement> array(JsonObject parent, String key) {
        JsonElement value = parent == null ? null : parent.get(key);
        return value != null && value.isJsonArray() ? value.getAsJsonArray()
                : Collections.<JsonElement>emptyList();
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement value = parent == null ? null : parent.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object == null ? null : object.get(key);
        if (value == null || !value.isJsonPrimitive()) {
            return "";
        }
        try {
            return value.getAsString();
        } catch (RuntimeException unreadable) {
            return "";
        }
    }

    private static int integer(JsonObject object, String key) {
        JsonElement value = object == null ? null : object.get(key);
        try {
            return value != null && value.isJsonPrimitive() ? value.getAsInt() : 0;
        } catch (RuntimeException unreadable) {
            return 0;
        }
    }

    private static boolean bool(JsonObject object, String key) {
        JsonElement value = object == null ? null : object.get(key);
        try {
            return value != null && value.isJsonPrimitive() && value.getAsBoolean();
        } catch (RuntimeException unreadable) {
            return false;
        }
    }
}
