package com.ninuna.losttales.compat.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import com.ninuna.losttales.util.LostTalesWords;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DiscordJson {
    public static final int PAGE_SIZE = 50;
    public static final int ERROR_UNKNOWN_EMOJI = 10014;

    private DiscordJson() {}

    static final int MAX_FILES = 3;
    static final int MAX_STICKERS = 2;

    public static final class Message {
        public final String id;
        public final String authorId;
        public final String authorName;
        public final boolean bot;
        public final String content;
        public final Map<String, String> mentionNames;
        public final String referencedMessageId;
        public final String editedTimestamp;
        public final String channelId;
        public final String authorAvatarUrl;
        public final String guildId;
        public final List<String> fileNames;
        public final List<String> stickerNames;
        public final String forwardedContent;

        Message(String id, String authorId, String authorName, boolean bot,
                String content, Map<String, String> mentionNames,
                String referencedMessageId, String editedTimestamp,
                String channelId, String authorAvatarUrl, String guildId,
                List<String> fileNames, List<String> stickerNames,
                String forwardedContent) {
            this.guildId = guildId == null ? "" : guildId;
            this.fileNames = fileNames == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(fileNames);
            this.stickerNames = stickerNames == null ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(stickerNames);
            this.forwardedContent = forwardedContent == null ? "" : forwardedContent;
            this.channelId = channelId == null ? "" : channelId;
            this.authorAvatarUrl = authorAvatarUrl == null ? "" : authorAvatarUrl;
            this.id = id;
            this.authorId = authorId;
            this.authorName = authorName;
            this.bot = bot;
            this.content = content;
            this.mentionNames = mentionNames;
            this.referencedMessageId = referencedMessageId;
            this.editedTimestamp = editedTimestamp;
        }

        public boolean isEdited() {
            return this.editedTimestamp != null
                    && this.editedTimestamp.length() > 0;
        }
    }

    public static List<Message> parseMessages(String json) {
        if (json == null || json.trim().length() == 0) {
            return null;
        }
        JsonElement root;
        try {
            root = new JsonParser().parse(json);
        } catch (RuntimeException exception) {
            return null;
        }
        if (root == null || !root.isJsonArray()) {
            return null;
        }
        JsonArray array = root.getAsJsonArray();
        List<Message> messages = new ArrayList<Message>(array.size());
        for (int index = array.size() - 1; index >= 0; index--) {
            Message message = parseMessage(array.get(index));
            if (message == null) {
                return null;
            }
            messages.add(message);
        }
        return messages;
    }

    private static Message parseMessage(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return null;
        }
        JsonObject object = element.getAsJsonObject();
        String id = string(object, "id");
        if (id.length() == 0) {
            return null;
        }
        JsonObject author = object.has("author")
                && object.get("author").isJsonObject()
                ? object.getAsJsonObject("author") : null;
        Map<String, String> mentions = new HashMap<String, String>();
        if (object.has("mentions") && object.get("mentions").isJsonArray()) {
            for (JsonElement value : object.getAsJsonArray("mentions")) {
                if (value.isJsonObject()) {
                    JsonObject user = value.getAsJsonObject();
                    String userId = string(user, "id");
                    if (userId.length() > 0) {
                        mentions.put(userId, memberName(member(user), user));
                    }
                }
            }
        }
        return new Message(id, author == null ? "" : string(author, "id"),
                author == null ? "" : memberName(member(object), author),
                author != null && bool(author, "bot"),
                string(object, "content"),
                Collections.unmodifiableMap(mentions),
                referencedMessageId(object),
                string(object, "edited_timestamp"),
                string(object, "channel_id"),
                author == null ? "" : avatarUrl(string(author, "id"),
                        string(author, "avatar")),
                string(object, "guild_id"),
                names(object, "attachments", "filename", MAX_FILES),
                names(object, "sticker_items", "name", MAX_STICKERS),
                forwardedContent(object));
    }

    private static List<String> names(JsonObject object, String field, String key, int most) {
        List<String> names = new ArrayList<String>();
        if (!object.has(field) || !object.get(field).isJsonArray()) {
            return names;
        }
        for (JsonElement value : object.getAsJsonArray(field)) {
            if (names.size() >= most) {
                break;
            }
            if (value.isJsonObject()) {
                String name = string(value.getAsJsonObject(), key);
                if (name.length() > 0) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    private static String forwardedContent(JsonObject object) {
        if (!object.has("message_reference") || !object.get("message_reference").isJsonObject()
                || !object.has("message_snapshots")
                || !object.get("message_snapshots").isJsonArray()) {
            return "";
        }
        JsonElement type = object.getAsJsonObject("message_reference").get("type");
        try {
            if (type == null || !type.isJsonPrimitive() || type.getAsInt() != 1) {
                return "";
            }
        } catch (RuntimeException notANumber) {
            return "";
        }
        for (JsonElement snapshot : object.getAsJsonArray("message_snapshots")) {
            if (snapshot.isJsonObject() && snapshot.getAsJsonObject().has("message")
                    && snapshot.getAsJsonObject().get("message").isJsonObject()) {
                return string(snapshot.getAsJsonObject().getAsJsonObject("message"), "content");
            }
        }
        return "";
    }

    static String avatarUrl(String userId, String avatarHash) {
        if (!DiscordChannelLinks.isSnowflake(userId) || avatarHash == null
                || !avatarHash.matches("(?:a_)?[0-9a-f]{1,64}")) {
            return "";
        }
        return "https://cdn.discordapp.com/avatars/" + userId + "/" + avatarHash
                + ".png?size=64";
    }

    public static final class Typing {
        public final String channelId;
        public final String userId;
        public final String name;
        public final boolean bot;

        Typing(String channelId, String userId, String name, boolean bot) {
            this.channelId = channelId;
            this.userId = userId;
            this.name = name;
            this.bot = bot;
        }
    }

    public static Typing parseTyping(JsonObject data) {
        if (data == null) {
            return null;
        }
        String channelId = string(data, "channel_id");
        String userId = string(data, "user_id");
        if (channelId.length() == 0 || userId.length() == 0) {
            return null;
        }
        JsonObject member = member(data);
        JsonObject user = member != null && member.has("user") && member.get("user").isJsonObject()
                ? member.getAsJsonObject("user") : null;
        return new Typing(channelId, userId,
                user == null ? "" : memberName(member, user),
                user != null && bool(user, "bot"));
    }

    public static Message parseMessage(JsonObject object) {
        return parseMessage((JsonElement)object);
    }

    public static final class Interaction {
        public static final int MANAGE_WEBHOOKS = 29;
        public static final int ADMINISTRATOR = 3;

        public final String id;
        public final String token;
        public final String applicationId;
        public final String name;
        public final Map<String, String> options;
        public final String channelId;
        public final String guildId;
        public final String userName;
        public final String memberPermissions;

        Interaction(String id, String token, String applicationId, String name,
                    Map<String, String> options, String channelId, String guildId,
                    String userName, String memberPermissions) {
            this.id = id;
            this.token = token;
            this.applicationId = applicationId;
            this.name = name;
            this.options = options;
            this.channelId = channelId;
            this.guildId = guildId;
            this.userName = userName;
            this.memberPermissions = memberPermissions == null ? "" : memberPermissions;
        }

        public boolean memberMay(int bit) {
            if (this.memberPermissions.length() == 0
                    || this.memberPermissions.length() > 40) {
                return false;
            }
            try {
                BigInteger bits = new BigInteger(this.memberPermissions);
                return bits.signum() >= 0
                        && (bits.testBit(bit) || bits.testBit(ADMINISTRATOR));
            } catch (NumberFormatException notABitfield) {
                return false;
            }
        }
    }

    public static Interaction parseInteraction(JsonObject object) {
        if (object == null) {
            return null;
        }
        JsonElement typeValue = object.get("type");
        int type;
        try {
            type = typeValue != null && typeValue.isJsonPrimitive() ? typeValue.getAsInt() : 0;
        } catch (RuntimeException malformed) {
            return null;
        }
        String id = string(object, "id");
        String token = string(object, "token");
        JsonObject data = object.has("data") && object.get("data").isJsonObject()
                ? object.getAsJsonObject("data") : null;
        if (type != 2 || id.length() == 0 || token.length() == 0 || data == null) {
            return null;
        }
        String name = string(data, "name");
        if (name.length() == 0) {
            return null;
        }
        Map<String, String> options = new HashMap<String, String>();
        if (data.has("options") && data.get("options").isJsonArray()) {
            for (JsonElement option : data.getAsJsonArray("options")) {
                if (option.isJsonObject()) {
                    JsonObject entry = option.getAsJsonObject();
                    String optionName = string(entry, "name");
                    if (optionName.length() > 0) {
                        options.put(optionName, string(entry, "value"));
                    }
                }
            }
        }
        JsonObject user = object.has("user") && object.get("user").isJsonObject()
                ? object.getAsJsonObject("user") : null;
        String permissions = "";
        JsonObject member = member(object);
        if (member != null) {
            permissions = string(member, "permissions");
            if (user == null) {
                user = member.has("user") && member.get("user").isJsonObject()
                        ? member.getAsJsonObject("user") : null;
            }
        }
        return new Interaction(id, token, string(object, "application_id"), name,
                Collections.unmodifiableMap(options), string(object, "channel_id"),
                string(object, "guild_id"), user == null ? "" : memberName(member, user),
                permissions);
    }

    public static String parseGatewayUrl(String json) {
        JsonObject object = parseObject(json);
        return object == null ? "" : string(object, "url");
    }

    public static String deferredReplyBody() {
        JsonObject data = new JsonObject();
        data.addProperty("flags", Integer.valueOf(64));
        JsonObject body = new JsonObject();
        body.addProperty("type", Integer.valueOf(5));
        body.add("data", data);
        return body.toString();
    }

    public static String followUpBody(String content) {
        JsonObject body = new JsonObject();
        body.addProperty("content", content == null ? "" : content);
        body.add("allowed_mentions", noMentions());
        return body.toString();
    }

    private static String referencedMessageId(JsonObject object) {
        if (!object.has("message_reference")
                || !object.get("message_reference").isJsonObject()) {
            return "";
        }
        JsonObject reference = object.getAsJsonObject("message_reference");
        JsonElement type = reference.get("type");
        try {
            if (type != null && type.isJsonPrimitive()
                    && type.getAsInt() != 0) {
                return "";
            }
        } catch (RuntimeException exception) {
            return "";
        }
        return string(reference, "message_id");
    }

    public static String parseCreatedMessageId(String json) {
        JsonObject object = parseObject(json);
        return object == null ? "" : string(object, "id");
    }

    public static final class ChannelInfo {
        public final String guildId;
        public final String channelId;

        ChannelInfo(String guildId, String channelId) {
            this.guildId = guildId;
            this.channelId = channelId;
        }
    }

    public static ChannelInfo parseWebhookInfo(String json) {
        return channelInfo(parseObject(json), "channel_id");
    }

    public static ChannelInfo parseChannelInfo(String json) {
        return channelInfo(parseObject(json), "id");
    }

    private static ChannelInfo channelInfo(JsonObject object, String channelKey) {
        if (object == null) {
            return null;
        }
        String guildId = string(object, "guild_id");
        String channelId = string(object, channelKey);
        return guildId.length() == 0 || channelId.length() == 0 ? null
                : new ChannelInfo(guildId, channelId);
    }

    private static JsonObject parseObject(String json) {
        if (json == null || json.trim().length() == 0) {
            return null;
        }
        try {
            JsonElement root = new JsonParser().parse(json);
            return root != null && root.isJsonObject()
                    ? root.getAsJsonObject() : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public static final class Reaction {
        public final String userId;
        public final String channelId;
        public final String messageId;
        public final String emojiId;
        public final String emojiName;
        public final String memberName;
        public final boolean bot;

        Reaction(String userId, String channelId, String messageId,
                 String emojiId, String emojiName, String memberName,
                 boolean bot) {
            this.userId = userId;
            this.channelId = channelId;
            this.messageId = messageId;
            this.emojiId = emojiId;
            this.emojiName = emojiName;
            this.memberName = memberName;
            this.bot = bot;
        }

        public ChatEmoji emoji() {
            if (this.emojiName.length() == 0) {
                return null;
            }
            if (this.emojiId.length() > 0) {
                return ChatEmoji.fromInputName(
                        this.emojiName.toLowerCase(Locale.ROOT));
            }
            ChatEmoji.UnicodeMatch match =
                    ChatEmoji.matchUnicode(this.emojiName, 0);
            if (match == null) {
                return null;
            }
            int end = match.length;
            while (end < this.emojiName.length()
                    && this.emojiName.charAt(end) == '\uFE0F') {
                end++;
            }
            return end == this.emojiName.length() ? match.emoji : null;
        }

        public String reactionKey() {
            ChatEmoji known = emoji();
            if (known != null) {
                return known.getName();
            }
            return this.emojiId.length() > 0
                    ? ChatForeignEmoji.customKey(this.emojiName, this.emojiId)
                    : ChatForeignEmoji.unicodeKey(this.emojiName);
        }
    }

    public static Reaction parseReaction(JsonObject data) {
        if (data == null) {
            return null;
        }
        String channelId = string(data, "channel_id");
        String messageId = string(data, "message_id");
        if (channelId.length() == 0 || messageId.length() == 0) {
            return null;
        }
        JsonObject emoji = data.has("emoji") && data.get("emoji").isJsonObject()
                ? data.getAsJsonObject("emoji") : null;
        JsonObject member = data.has("member") && data.get("member").isJsonObject()
                ? data.getAsJsonObject("member") : null;
        JsonObject user = member != null && member.has("user")
                && member.get("user").isJsonObject()
                ? member.getAsJsonObject("user") : null;
        return new Reaction(string(data, "user_id"), channelId, messageId,
                emoji == null ? "" : string(emoji, "id"),
                emoji == null ? "" : string(emoji, "name"),
                memberName(member, user),
                user != null && bool(user, "bot"));
    }

    static final int MAX_REACTION_KINDS = 20;
    public static final int MAX_REACTORS_READ = 100;

    public static final class ReactionCount {
        public final String emojiId;
        public final String emojiName;
        public final int members;
        public final boolean burst;

        ReactionCount(String emojiId, String emojiName, int members, boolean burst) {
            this.emojiId = emojiId == null ? "" : emojiId;
            this.emojiName = emojiName == null ? "" : emojiName;
            this.members = Math.max(0, members);
            this.burst = burst;
        }

        public String reactionKey() {
            return new Reaction("", "", "", this.emojiId, this.emojiName, "", false)
                    .reactionKey();
        }

        public String pathForm() {
            if (this.emojiId.length() > 0) {
                return isCustomPathForm(this.emojiName + ":" + this.emojiId)
                        ? this.emojiName + ":" + this.emojiId : "";
            }
            return this.emojiName;
        }
    }

    static boolean isCustomPathForm(String form) {
        int colon = form == null ? -1 : form.indexOf(':');
        return colon > 0 && form.substring(0, colon).matches("\\w{1,32}")
                && ChatForeignEmoji.isCustomId(form.substring(colon + 1));
    }

    public static Map<String, List<ReactionCount>> parseReactionCounts(String json) {
        JsonArray array = parseArray(json);
        if (array == null) {
            return null;
        }
        Map<String, List<ReactionCount>> byMessage =
                new HashMap<String, List<ReactionCount>>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject message = element.getAsJsonObject();
            String id = string(message, "id");
            if (id.length() == 0 || !message.has("reactions")
                    || !message.get("reactions").isJsonArray()) {
                continue;
            }
            List<ReactionCount> counts = new ArrayList<ReactionCount>();
            for (JsonElement value : message.getAsJsonArray("reactions")) {
                if (counts.size() >= MAX_REACTION_KINDS) {
                    break;
                }
                if (!value.isJsonObject()) {
                    continue;
                }
                JsonObject reaction = value.getAsJsonObject();
                JsonObject emoji = reaction.has("emoji")
                        && reaction.get("emoji").isJsonObject()
                        ? reaction.getAsJsonObject("emoji") : null;
                if (emoji == null) {
                    continue;
                }
                JsonObject details = reaction.has("count_details")
                        && reaction.get("count_details").isJsonObject()
                        ? reaction.getAsJsonObject("count_details") : null;
                int burst = details == null ? 0 : number(details, "burst");
                int members = number(reaction, "count")
                        - (bool(reaction, "me") ? 1 : 0)
                        - (bool(reaction, "me_burst") ? 1 : 0);
                counts.add(new ReactionCount(string(emoji, "id"), string(emoji, "name"),
                        members, burst > (bool(reaction, "me_burst") ? 1 : 0)));
            }
            if (!counts.isEmpty()) {
                byMessage.put(id, Collections.unmodifiableList(counts));
            }
        }
        return byMessage;
    }

    public static final class Reactor {
        public final String userId;
        public final String name;
        public final boolean bot;

        Reactor(String userId, String name, boolean bot) {
            this.userId = userId;
            this.name = name;
            this.bot = bot;
        }
    }

    public static List<Reactor> parseReactors(String json) {
        JsonArray array = parseArray(json);
        if (array == null) {
            return null;
        }
        List<Reactor> reactors = new ArrayList<Reactor>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                return null;
            }
            JsonObject user = element.getAsJsonObject();
            String id = string(user, "id");
            if (id.length() == 0) {
                return null;
            }
            if (reactors.size() < MAX_REACTORS_READ) {
                reactors.add(new Reactor(id, memberName(null, user), bool(user, "bot")));
            }
        }
        return reactors;
    }

    private static JsonArray parseArray(String json) {
        if (json == null || json.trim().length() == 0) {
            return null;
        }
        try {
            JsonElement root = new JsonParser().parse(json);
            return root != null && root.isJsonArray() ? root.getAsJsonArray() : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static int number(JsonObject object, String key) {
        JsonElement value = object.get(key);
        try {
            return value != null && value.isJsonPrimitive()
                    && value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : 0;
        } catch (RuntimeException exception) {
            return 0;
        }
    }

    static String memberName(JsonObject member, JsonObject user) {
        String nick = member == null ? "" : string(member, "nick");
        if (nick.length() > 0) {
            return nick;
        }
        String global = user == null ? "" : string(user, "global_name");
        return global.length() > 0 ? global : user == null ? ""
                : string(user, "username");
    }

    private static JsonObject member(JsonObject object) {
        return object != null && object.has("member")
                && object.get("member").isJsonObject()
                ? object.getAsJsonObject("member") : null;
    }

    public static String webhookEmbedBody(DiscordNotice notice, LostTalesWords words) {
        JsonObject author = new JsonObject();
        author.addProperty("name", notice == null ? "" : notice.getText(words));
        if (notice != null && notice.getIconUrl().length() > 0) {
            author.addProperty("icon_url", notice.getIconUrl());
        }
        JsonObject embed = new JsonObject();
        embed.addProperty("color", Integer.valueOf(
                notice == null ? 0 : notice.getColor()));
        embed.add("author", author);
        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        JsonObject body = new JsonObject();
        body.add("embeds", embeds);
        body.add("allowed_mentions", noMentions());
        return body.toString();
    }

    private static final int MAX_WEBHOOK_NAME = 80;

    static String webhookUsername(String name) {
        if (name == null) {
            return "";
        }
        String cleaned = name.trim()
                .replace("```", "ˋˋˋ")
                .replace('@', '＠')
                .replace('#', '＃')
                .replace(':', '꞉');
        cleaned = disguise(cleaned, "discord", 4, 'ο', 'Ο');
        cleaned = disguise(cleaned, "clyde", 2, 'у', 'Υ');
        if ("everyone".equalsIgnoreCase(cleaned)) {
            cleaned = disguise(cleaned, cleaned, 0, 'е', 'Е');
        } else if ("here".equalsIgnoreCase(cleaned)) {
            cleaned = disguise(cleaned, cleaned, 1, 'е', 'Е');
        }
        if (cleaned.length() > MAX_WEBHOOK_NAME) {
            int end = MAX_WEBHOOK_NAME;
            if (Character.isHighSurrogate(cleaned.charAt(end - 1))) {
                end--;
            }
            cleaned = cleaned.substring(0, end).trim();
        }
        return cleaned;
    }

    private static String disguise(String text, String word, int at,
                                   char lower, char upper) {
        StringBuilder out = null;
        int index = 0;
        while (index + word.length() <= text.length()) {
            if (text.regionMatches(true, index, word, 0, word.length())) {
                if (out == null) {
                    out = new StringBuilder(text);
                }
                char original = text.charAt(index + at);
                out.setCharAt(index + at,
                        Character.isUpperCase(original) ? upper : lower);
                // A match overlapping this one would hold the swapped letter, so the next starts
                // after it.
                index += at + 1;
            } else {
                index++;
            }
        }
        return out == null ? text : out.toString();
    }

    public static String webhookLineBody(String username, String avatarUrl,
                                         String content, List<String> pinged) {
        JsonObject body = new JsonObject();
        body.addProperty("content", content == null ? "" : content);
        String name = webhookUsername(username);
        if (name.length() > 0) {
            body.addProperty("username", name);
        }
        if (avatarUrl != null && avatarUrl.length() > 0) {
            body.addProperty("avatar_url", avatarUrl);
        }
        JsonObject allowedMentions = noMentions();
        if (pinged != null && !pinged.isEmpty()) {
            JsonArray users = new JsonArray();
            for (String userId : pinged) {
                if (DiscordChannelLinks.isSnowflake(userId)) {
                    users.add(new JsonPrimitive(userId));
                }
            }
            allowedMentions.add("users", users);
        }
        body.add("allowed_mentions", allowedMentions);
        return body.toString();
    }

    public static String webhookLineEditBody(String content) {
        JsonObject body = new JsonObject();
        body.addProperty("content", content == null ? "" : content);
        body.add("allowed_mentions", noMentions());
        return body.toString();
    }

    static String stringOf(JsonObject object, String key) {
        return object == null ? "" : string(object, key);
    }

    public static String createWebhookBody(String name) {
        JsonObject body = new JsonObject();
        body.addProperty("name", webhookUsername(name));
        return body.toString();
    }

    public static String parseCreatedWebhookUrl(String json) {
        JsonObject object = parseObject(json);
        if (object == null) {
            return "";
        }
        String url = "https://discord.com/api/webhooks/" + string(object, "id")
                + "/" + string(object, "token");
        return DiscordChannelLinks.isDiscordWebhook(url) ? url : "";
    }

    private static JsonObject noMentions() {
        JsonObject allowedMentions = new JsonObject();
        allowedMentions.add("parse", new JsonArray());
        return allowedMentions;
    }

    public static String channelTopicBody(String topic) {
        JsonObject body = new JsonObject();
        body.addProperty("topic", topic == null ? "" : topic);
        return body.toString();
    }

    public static int errorCode(String json) {
        JsonObject object = parseObject(json);
        JsonElement code = object == null ? null : object.get("code");
        try {
            return code != null && code.isJsonPrimitive()
                    && code.getAsJsonPrimitive().isNumber()
                    ? code.getAsInt() : 0;
        } catch (RuntimeException exception) {
            return 0;
        }
    }

    public static long retryAfterMillis(String json) {
        return retryAfterMillis(json, DiscordRateLimit.MAX_RESET_MILLIS);
    }

    public static long retryAfterMillis(String json, long maxMillis) {
        if (json == null) {
            return 0L;
        }
        try {
            JsonElement root = new JsonParser().parse(json);
            if (root != null && root.isJsonObject()
                    && root.getAsJsonObject().has("retry_after")) {
                double seconds = root.getAsJsonObject()
                        .get("retry_after").getAsDouble();
                if (!(seconds > 0.0D)) {
                    return 0L;
                }
                double millis = Math.ceil(seconds * 1000.0D);
                return millis >= maxMillis ? maxMillis : (long)millis;
            }
        } catch (RuntimeException ignored) {
            // Not the shape Discord documents, so back off by default.
        }
        return 0L;
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        if (value == null || value.isJsonNull() || !value.isJsonPrimitive()) {
            return "";
        }
        try {
            return value.getAsString();
        } catch (RuntimeException exception) {
            return "";
        }
    }

    private static boolean bool(JsonObject object, String key) {
        JsonElement value = object.get(key);
        try {
            return value != null && value.isJsonPrimitive()
                    && value.getAsBoolean();
        } catch (RuntimeException exception) {
            return false;
        }
    }
}
