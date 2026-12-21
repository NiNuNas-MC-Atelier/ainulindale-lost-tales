package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.util.regex.Pattern;

public final class DiscordHttp {
    static final String API_BASE = "https://discord.com/api/v10";
    private static final int CONNECT_TIMEOUT_MILLIS = 5000;
    private static final int READ_TIMEOUT_MILLIS = 8000;
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final String USER_AGENT = "DiscordBot (losttales, "
            + LostTalesMetaData.MOD_VERSION + ")";
    private static final Pattern ADDRESS_TOKEN =
            Pattern.compile("(/(?:webhooks|interactions)/\\d+/)[^/?#\\s]+");

    private DiscordHttp() {}

    // Webhook and slash command tokens are blanked. Anyone holding a webhook address can post
    // through it.
    public static String describe(Throwable failure) {
        if (failure == null) {
            return "";
        }
        String message = failure.getMessage();
        String text = failure.getClass().getSimpleName()
                + (message == null ? "" : ": " + message);
        return ADDRESS_TOKEN.matcher(text).replaceAll("$1***");
    }

    static final class Reply {
        final int status;
        final String body;
        final DiscordRateLimit limit;

        Reply(int status, String body, DiscordRateLimit limit) {
            this.status = status;
            this.body = body == null ? "" : body;
            this.limit = limit == null ? DiscordRateLimit.NONE : limit;
        }

        boolean isSuccess() {
            return this.status >= 200 && this.status < 300;
        }
    }

    static Reply getMessages(String botToken, String channelId,
                             String afterId, int limit) throws IOException {
        StringBuilder url = new StringBuilder(API_BASE)
                .append("/channels/").append(channelId)
                .append("/messages?limit=").append(limit);
        if (afterId != null && afterId.length() > 0) {
            url.append("&after=").append(afterId);
        }
        HttpURLConnection connection = open(url.toString(), "GET");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, null);
    }

    static Reply postTyping(String botToken, String channelId)
            throws IOException {
        HttpURLConnection connection = open(
                API_BASE + "/channels/" + channelId + "/typing", "POST");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, "");
    }

    static Reply postWebhook(String webhookUrl, String body) throws IOException {
        HttpURLConnection connection = open(webhookUrl
                + (webhookUrl.indexOf('?') < 0 ? "?" : "&") + "wait=true",
                "POST");
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static Reply getWebhookInfo(String webhookUrl) throws IOException {
        return exchange(open(webhookUrl, "GET"), null);
    }

    static Reply getChannel(String botToken, String channelId) throws IOException {
        HttpURLConnection connection = open(
                API_BASE + "/channels/" + channelId, "GET");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, null);
    }

    static Reply editWebhookMessage(String webhookUrl, String messageId,
                                    String body) throws IOException {
        HttpURLConnection connection =
                open(webhookMessageUrl(webhookUrl, messageId), "POST");
        DiscordHttpPatch.apply(connection);
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static Reply deleteWebhookMessage(String webhookUrl, String messageId)
            throws IOException {
        return exchange(open(webhookMessageUrl(webhookUrl, messageId),
                "DELETE"), null);
    }

    static Reply createWebhook(String botToken, String channelId, String body)
            throws IOException {
        HttpURLConnection connection = open(
                API_BASE + "/channels/" + channelId + "/webhooks", "POST");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static Reply deleteWebhook(String webhookUrl) throws IOException {
        return exchange(open(webhookUrl, "DELETE"), null);
    }

    static Reply putOwnReaction(String botToken, String channelId,
                                String messageId, String emoji)
            throws IOException {
        HttpURLConnection connection = open(
                ownReactionUrl(channelId, messageId, emoji), "PUT");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, "");
    }

    static Reply deleteOwnReaction(String botToken, String channelId,
                                   String messageId, String emoji)
            throws IOException {
        HttpURLConnection connection = open(
                ownReactionUrl(channelId, messageId, emoji), "DELETE");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, null);
    }

    static String ownReactionUrl(String channelId, String messageId,
                                 String emoji) throws IOException {
        String segment = ChatForeignEmoji.isCustom(emoji) ? emoji
                : URLEncoder.encode(emoji, "UTF-8");
        return API_BASE + "/channels/" + channelId + "/messages/" + messageId
                + "/reactions/" + segment + "/@me";
    }

    static Reply getReactors(String botToken, String channelId, String messageId,
                             String pathForm, boolean burst) throws IOException {
        HttpURLConnection connection = open(reactorsUrl(channelId, messageId,
                pathForm, burst), "GET");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, null);
    }

    static String reactorsUrl(String channelId, String messageId, String pathForm,
                              boolean burst) throws IOException {
        if (!DiscordChannelLinks.isSnowflake(channelId)
                || !DiscordChannelLinks.isSnowflake(messageId)
                || pathForm == null || pathForm.length() == 0) {
            throw new IOException("not a reaction Discord can be asked about");
        }
        String segment = DiscordJson.isCustomPathForm(pathForm) ? pathForm
                : URLEncoder.encode(pathForm, "UTF-8");
        return API_BASE + "/channels/" + channelId + "/messages/" + messageId
                + "/reactions/" + segment + "?limit=" + DiscordJson.MAX_REACTORS_READ
                + "&type=" + (burst ? 1 : 0);
    }

    private static String webhookMessageUrl(String webhookUrl,
                                            String messageId) {
        int query = webhookUrl.indexOf('?');
        String base = query < 0 ? webhookUrl
                : webhookUrl.substring(0, query);
        return base + "/messages/" + messageId;
    }

    static Reply getGateway(String botToken) throws IOException {
        HttpURLConnection connection = open(API_BASE + "/gateway/bot", "GET");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        return exchange(connection, null);
    }

    static Reply putGuildCommands(String botToken, String applicationId, String guildId,
                                  String body) throws IOException {
        HttpURLConnection connection = open(API_BASE + "/applications/" + applicationId
                + "/guilds/" + guildId + "/commands", "PUT");
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static Reply postInteractionCallback(String interactionId, String interactionToken,
                                         String body) throws IOException {
        HttpURLConnection connection = open(API_BASE + "/interactions/" + interactionId
                + "/" + interactionToken + "/callback", "POST");
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static Reply patchInteractionOriginal(String applicationId, String interactionToken,
                                          String body) throws IOException {
        HttpURLConnection connection = open(API_BASE + "/webhooks/" + applicationId + "/"
                + interactionToken + "/messages/@original", "POST");
        DiscordHttpPatch.apply(connection);
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static Reply patchChannel(String botToken, String channelId, String body)
            throws IOException {
        HttpURLConnection connection = open(
                API_BASE + "/channels/" + channelId, "POST");
        DiscordHttpPatch.apply(connection);
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        connection.setRequestProperty("Content-Type", "application/json");
        return exchange(connection, body);
    }

    static final class PatchUnsupportedException extends IOException {
        private static final long serialVersionUID = 1L;

        PatchUnsupportedException(String reason) {
            super(reason);
        }
    }

    // Follows no redirects, since the Authorization header must never reach another host.
    static HttpURLConnection open(String url, String method)
            throws IOException {
        HttpURLConnection connection =
                (HttpURLConnection)new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        connection.setReadTimeout(READ_TIMEOUT_MILLIS);
        connection.setUseCaches(false);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setRequestProperty("Accept", "application/json");
        return connection;
    }

    // A redirect counts as a failure, since Discord's API never sends one.
    static Reply exchange(HttpURLConnection connection, String body)
            throws IOException {
        // A reply read to its end hands the socket back to the keep-alive pool. Only a broken
        // exchange closes it.
        boolean complete = false;
        try {
            if (body != null) {
                byte[] bytes = body.getBytes(UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                OutputStream out = connection.getOutputStream();
                try {
                    out.write(bytes);
                } finally {
                    out.close();
                }
            }
            int status = connection.getResponseCode();
            if (status >= 300 && status < 400) {
                throw new IOException("Discord answered HTTP " + status
                        + ", a redirect, which is not followed");
            }
            DiscordRateLimit limit = rateLimitOf(connection);
            InputStream stream = status >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            Reply reply = new Reply(status, readBounded(stream), limit);
            complete = true;
            return reply;
        } finally {
            if (!complete) {
                connection.disconnect();
            }
        }
    }

    private static DiscordRateLimit rateLimitOf(HttpURLConnection connection) {
        try {
            return DiscordRateLimit.parse(
                    connection.getHeaderField("X-RateLimit-Remaining"),
                    connection.getHeaderField("X-RateLimit-Reset-After"),
                    connection.getHeaderField("X-RateLimit-Bucket"),
                    connection.getHeaderField("X-RateLimit-Global"),
                    connection.getHeaderField("X-RateLimit-Scope"));
        } catch (RuntimeException unreadable) {
            return DiscordRateLimit.NONE;
        }
    }

    private static String readBounded(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = stream.read(chunk)) >= 0) {
                if (buffer.size() + read > MAX_RESPONSE_BYTES) {
                    throw new IOException("Discord reply exceeds "
                            + MAX_RESPONSE_BYTES + " bytes");
                }
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), UTF_8);
        } finally {
            stream.close();
        }
    }
}
