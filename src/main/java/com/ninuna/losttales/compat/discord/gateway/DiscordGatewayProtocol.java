package com.ninuna.losttales.compat.discord.gateway;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class DiscordGatewayProtocol {

    public static final int OP_DISPATCH = 0;
    public static final int OP_HEARTBEAT = 1;
    public static final int OP_IDENTIFY = 2;
    public static final int OP_RESUME = 6;
    public static final int OP_RECONNECT = 7;
    public static final int OP_REQUEST_GUILD_MEMBERS = 8;
    public static final int OP_INVALID_SESSION = 9;
    public static final int OP_HELLO = 10;
    public static final int OP_HEARTBEAT_ACK = 11;
    public static final int INTENTS = 1 | (1 << 9) | (1 << 10) | (1 << 11) | (1 << 15);
    public static final int MEMBER_INTENTS = (1 << 1) | (1 << 8);
    public static final int LARGE_THRESHOLD = 250;
    static final long DEFAULT_HEARTBEAT_MILLIS = 41250L;
    static final long MIN_HEARTBEAT_MILLIS = 1000L;
    static final long MAX_HEARTBEAT_MILLIS = 60000L;

    public static final class Action {
        public enum Type {
            SEND,
            HEARTBEAT_EVERY,
            RECONNECT,
            READY,
            EVENT
        }

        public final Type type;
        public final String payload;
        public final long intervalMillis;
        public final boolean resume;
        public final String name;
        public final JsonObject data;

        private Action(Type type, String payload, long intervalMillis, boolean resume,
                       String name, JsonObject data) {
            this.type = type;
            this.payload = payload;
            this.intervalMillis = intervalMillis;
            this.resume = resume;
            this.name = name;
            this.data = data;
        }

        static Action send(String payload) {
            return new Action(Type.SEND, payload, 0L, false, "", null);
        }

        static Action heartbeatEvery(long intervalMillis) {
            return new Action(Type.HEARTBEAT_EVERY, "", intervalMillis, false, "", null);
        }

        static Action reconnect(boolean resume) {
            return new Action(Type.RECONNECT, "", 0L, resume, "", null);
        }

        static Action ready(JsonObject data) {
            return new Action(Type.READY, "", 0L, false, "READY", data);
        }

        static Action event(String name, JsonObject data) {
            return new Action(Type.EVENT, "", 0L, false, name, data);
        }
    }

    static final int MAX_GATEWAY_URL_LENGTH = 256;

    private final String token;
    // Read by the server thread too.
    private volatile int intents;
    // Read by the heartbeat thread too.
    private volatile long sequence = -1L;
    private String sessionId = "";
    private String resumeGatewayUrl = "";
    private volatile boolean heartbeatAcknowledged = true;

    public DiscordGatewayProtocol(String token, int intents) {
        this.token = token == null ? "" : token;
        this.intents = intents;
    }

    public static boolean isDiscordGateway(String url) {
        if (url == null || url.length() == 0 || url.length() > MAX_GATEWAY_URL_LENGTH) {
            return false;
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException malformed) {
            return false;
        }
        String host = uri.getHost();
        String path = uri.getRawPath();
        if (!"wss".equalsIgnoreCase(uri.getScheme()) || host == null
                || uri.getRawUserInfo() != null
                || uri.getPort() != -1 && uri.getPort() != 443
                || uri.getRawQuery() != null || uri.getRawFragment() != null
                || path != null && path.length() > 0 && !"/".equals(path)) {
            return false;
        }
        String name = host.toLowerCase(Locale.ROOT);
        return name.equals("discord.gg") || name.endsWith(".discord.gg");
    }

    public boolean canResume() {
        return this.sessionId.length() > 0 && this.sequence >= 0L;
    }

    public String getResumeGatewayUrl() {
        return canResume() ? this.resumeGatewayUrl : "";
    }

    public int getIntents() {
        return this.intents;
    }

    public void dropIntents(int dropped) {
        this.intents &= ~dropped;
    }

    public void forgetSession() {
        this.sessionId = "";
        this.sequence = -1L;
        this.resumeGatewayUrl = "";
    }

    public void onConnected() {
        this.heartbeatAcknowledged = true;
    }

    public List<Action> onPayload(String json) {
        JsonObject payload = parse(json);
        if (payload == null) {
            return Collections.emptyList();
        }
        int op = integer(payload, "op", -1);
        JsonElement sequenceValue = payload.get("s");
        if (sequenceValue != null && sequenceValue.isJsonPrimitive()) {
            try {
                this.sequence = sequenceValue.getAsLong();
            } catch (RuntimeException ignored) {
                // A sequence that isn't a number is left as it was.
            }
        }
        List<Action> actions = new ArrayList<Action>();
        switch (op) {
            case OP_HELLO:
                JsonObject hello = object(payload, "d");
                long interval = hello == null ? DEFAULT_HEARTBEAT_MILLIS
                        : integer(hello, "heartbeat_interval",
                                (int)DEFAULT_HEARTBEAT_MILLIS);
                this.heartbeatAcknowledged = true;
                actions.add(Action.heartbeatEvery(Math.max(MIN_HEARTBEAT_MILLIS,
                        Math.min(MAX_HEARTBEAT_MILLIS, interval))));
                actions.add(Action.send(canResume() ? resumePayload() : identifyPayload()));
                break;
            case OP_HEARTBEAT:
                actions.add(Action.send(heartbeatPayload()));
                break;
            case OP_HEARTBEAT_ACK:
                this.heartbeatAcknowledged = true;
                break;
            case OP_RECONNECT:
                actions.add(Action.reconnect(true));
                break;
            case OP_INVALID_SESSION:
                JsonElement resumable = payload.get("d");
                boolean resume = resumable != null && resumable.isJsonPrimitive()
                        && bool(resumable);
                if (!resume) {
                    forgetSession();
                }
                actions.add(Action.reconnect(resume));
                break;
            case OP_DISPATCH:
                String name = string(payload, "t");
                JsonObject data = object(payload, "d");
                if ("READY".equals(name) && data != null) {
                    this.sessionId = string(data, "session_id");
                    String resumeAt = string(data, "resume_gateway_url");
                    this.resumeGatewayUrl = isDiscordGateway(resumeAt) ? resumeAt : "";
                    actions.add(Action.ready(data));
                } else if (name.length() > 0 && data != null) {
                    actions.add(Action.event(name, data));
                }
                break;
            default:
                break;
        }
        return actions;
    }

    public List<Action> onHeartbeatDue() {
        if (!this.heartbeatAcknowledged) {
            return Collections.singletonList(Action.reconnect(true));
        }
        this.heartbeatAcknowledged = false;
        return Collections.singletonList(Action.send(heartbeatPayload()));
    }

    public String heartbeatPayload() {
        JsonObject payload = new JsonObject();
        payload.addProperty("op", Integer.valueOf(OP_HEARTBEAT));
        if (this.sequence < 0L) {
            payload.add("d", com.google.gson.JsonNull.INSTANCE);
        } else {
            payload.addProperty("d", Long.valueOf(this.sequence));
        }
        return payload.toString();
    }

    public String identifyPayload() {
        JsonObject properties = new JsonObject();
        properties.addProperty("os", System.getProperty("os.name", "unknown"));
        properties.addProperty("browser", "losttales");
        properties.addProperty("device", "losttales");
        JsonObject data = new JsonObject();
        data.addProperty("token", this.token);
        data.addProperty("intents", Integer.valueOf(this.intents));
        data.add("properties", properties);
        if ((this.intents & MEMBER_INTENTS) != 0) {
            data.addProperty("large_threshold", Integer.valueOf(LARGE_THRESHOLD));
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("op", Integer.valueOf(OP_IDENTIFY));
        payload.add("d", data);
        return payload.toString();
    }

    public String resumePayload() {
        JsonObject data = new JsonObject();
        data.addProperty("token", this.token);
        data.addProperty("session_id", this.sessionId);
        data.addProperty("seq", Long.valueOf(this.sequence));
        JsonObject payload = new JsonObject();
        payload.addProperty("op", Integer.valueOf(OP_RESUME));
        payload.add("d", data);
        return payload.toString();
    }

    public static String requestMembersPayload(String guildId) {
        JsonObject data = new JsonObject();
        data.addProperty("guild_id", guildId == null ? "" : guildId);
        data.addProperty("query", "");
        data.addProperty("limit", Integer.valueOf(0));
        data.addProperty("presences", Boolean.TRUE);
        JsonObject payload = new JsonObject();
        payload.addProperty("op", Integer.valueOf(OP_REQUEST_GUILD_MEMBERS));
        payload.add("d", data);
        return payload.toString();
    }

    public static List<String> guildIds(JsonObject ready) {
        List<String> ids = new ArrayList<String>();
        JsonElement guilds = ready == null ? null : ready.get("guilds");
        if (guilds == null || !guilds.isJsonArray()) {
            return ids;
        }
        for (JsonElement guild : (JsonArray)guilds) {
            if (guild.isJsonObject()) {
                String id = string(guild.getAsJsonObject(), "id");
                if (id.length() > 0) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    public static String applicationId(JsonObject ready) {
        JsonObject application = ready == null ? null : object(ready, "application");
        return application == null ? "" : string(application, "id");
    }

    private static JsonObject parse(String json) {
        if (json == null || json.trim().length() == 0) {
            return null;
        }
        try {
            JsonElement root = new JsonParser().parse(json);
            return root != null && root.isJsonObject() ? root.getAsJsonObject() : null;
        } catch (RuntimeException malformed) {
            return null;
        }
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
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

    private static int integer(JsonObject object, String key, int fallback) {
        JsonElement value = object.get(key);
        try {
            return value != null && value.isJsonPrimitive() ? value.getAsInt() : fallback;
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static boolean bool(JsonElement value) {
        try {
            return value.getAsBoolean();
        } catch (RuntimeException exception) {
            return false;
        }
    }
}
