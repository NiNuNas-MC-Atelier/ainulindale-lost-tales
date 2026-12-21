package com.ninuna.losttales.chat.moderation;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.storage.WorldClock;
import cpw.mods.fml.common.FMLLog;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

// Off by default since it records whispers. A write failure turns it off for the session, so chat
// never breaks because of it.
public final class ChatAuditLog {

    static final String DIRECTORY = "logs/losttales-chat";
    static final String FILE_PREFIX = "chat-";
    static final String FILE_SUFFIX = ".jsonl";
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;

    private static File directory;
    private static Writer writer;
    private static String writerFileName;
    private static boolean failedThisSession;

    private ChatAuditLog() {}

    public static synchronized void onServerStarting() {
        closeWriter();
        directory = null;
        writerFileName = null;
        failedThisSession = false;
        if (!LostTalesConfig.chatAuditLogEnabled) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) {
            return;
        }
        directory = server.getFile(DIRECTORY);
        pruneExpiredFiles(System.currentTimeMillis());
    }

    public static synchronized void onServerStopping() {
        closeWriter();
        directory = null;
        writerFileName = null;
        failedThisSession = false;
    }

    public static void logMessage(long messageId, String channel,
                                  UUID account, String accountName,
                                  UUID characterId, String identityName,
                                  String whisperTarget, String text,
                                  boolean action) {
        append(action ? "action" : "message", messageId, account,
                accountName, characterId, identityName, channel,
                whisperTarget, text);
    }

    public static void logDiscordMessage(long messageId, String channel,
                                         UUID senderId, String displayName,
                                         String text) {
        append("discord_message", messageId, senderId, displayName, null,
                "", channel, "", text);
    }

    public static void logDiscordEdit(long messageId, UUID senderId,
                                      String displayName, String text) {
        append("discord_edit", messageId, senderId, displayName, null, "", "",
                "", text);
    }

    public static void logDiscordDelete(long messageId, UUID senderId,
                                        String displayName) {
        append("discord_delete", messageId, senderId, displayName, null, "",
                "", "", "");
    }

    public static void logEdit(long messageId, UUID account,
                               String accountName, String text) {
        append("edit", messageId, account, accountName, null, "", "", "",
                text);
    }

    public static void logDelete(long messageId, UUID account,
                                 String accountName) {
        append("delete", messageId, account, accountName, null, "", "", "",
                "");
    }

    public static void logModerationDelete(long messageId, UUID operator,
                                           String operatorName,
                                           String authorName) {
        append("delete_by_operator", messageId, operator, operatorName,
                null, authorName, "", "", "");
    }

    private static synchronized void append(String event, long messageId,
                                            UUID account, String accountName,
                                            UUID characterId,
                                            String identityName,
                                            String channel,
                                            String whisperTarget,
                                            String text) {
        if (!LostTalesConfig.chatAuditLogEnabled || directory == null
                || failedThisSession) {
            return;
        }
        long now = System.currentTimeMillis();
        try {
            Writer out = writerFor(now);
            out.write(buildLine(now, event, messageId, account, accountName,
                    characterId, identityName, channel, whisperTarget,
                    text));
            out.write('\n');
            out.flush();
        } catch (IOException exception) {
            failedThisSession = true;
            closeWriter();
            FMLLog.severe("[%s] The chat audit log is off for this run: %s",
                    LostTalesMetaData.MOD_ID, exception.toString());
        }
    }

    static String buildLine(long atMillis, String event, long messageId,
                            UUID account, String accountName,
                            UUID characterId, String identityName,
                            String channel, String whisperTarget,
                            String text) {
        StringBuilder line = new StringBuilder(160);
        line.append("{\"at\":\"").append(utcTimestamp(atMillis));
        line.append("\",\"event\":\"").append(jsonEscape(event));
        line.append("\",\"messageId\":").append(messageId);
        line.append(",\"account\":\"")
                .append(account == null ? "" : account.toString());
        line.append("\",\"accountName\":\"").append(jsonEscape(accountName));
        if (characterId != null) {
            line.append("\",\"characterId\":\"")
                    .append(characterId.toString());
        }
        if (identityName != null && identityName.length() > 0) {
            line.append("\",\"identity\":\"").append(jsonEscape(identityName));
        }
        if (channel != null && channel.length() > 0) {
            line.append("\",\"channel\":\"").append(jsonEscape(channel));
        }
        if (whisperTarget != null && whisperTarget.length() > 0) {
            line.append("\",\"target\":\"").append(jsonEscape(whisperTarget));
        }
        line.append("\",\"text\":\"").append(jsonEscape(text)).append("\"}");
        return line.toString();
    }

    static String jsonEscape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '"' || character == '\\') {
                escaped.append('\\').append(character);
            } else if (character == '\n') {
                escaped.append("\\n");
            } else if (character == '\r') {
                escaped.append("\\r");
            } else if (character == '\t') {
                escaped.append("\\t");
            } else if (character < 0x20) {
                escaped.append(String.format(Locale.ROOT, "\\u%04x",
                        Integer.valueOf(character)));
            } else {
                escaped.append(character);
            }
        }
        return escaped.toString();
    }

    static String fileNameFor(long atMillis) {
        return FILE_PREFIX + utcDay(atMillis) + FILE_SUFFIX;
    }

    static boolean isExpiredFileName(String fileName, long nowMillis,
                                     int retentionDays) {
        return isExpiredFileName(fileName, nowMillis, retentionDays, WorldClock.NONE);
    }

    static boolean isExpiredFileName(String fileName, long nowMillis,
                                     int retentionDays, WorldClock.Hold hold) {
        if (fileName == null || !fileName.startsWith(FILE_PREFIX)
                || !fileName.endsWith(FILE_SUFFIX)) {
            return false;
        }
        String day = fileName.substring(FILE_PREFIX.length(),
                fileName.length() - FILE_SUFFIX.length());
        SimpleDateFormat format = utcFormat("yyyy-MM-dd");
        format.setLenient(false);
        Date parsed;
        try {
            parsed = format.parse(day);
        } catch (java.text.ParseException ignored) {
            return false;
        }
        long keepDays = Math.max(1, retentionDays);
        long expiresAt = parsed.getTime() + keepDays * DAY_MILLIS;
        return expiresAt < nowMillis && !hold.holds(expiresAt);
    }

    private static Writer writerFor(long nowMillis) throws IOException {
        String fileName = fileNameFor(nowMillis);
        if (writer != null && fileName.equals(writerFileName)) {
            return writer;
        }
        closeWriter();
        pruneExpiredFiles(nowMillis);
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("cannot create " + directory);
        }
        writer = new OutputStreamWriter(new FileOutputStream(
                new File(directory, fileName), true), UTF_8);
        writerFileName = fileName;
        return writer;
    }

    public static synchronized void pruneExpired() {
        pruneExpiredFiles(System.currentTimeMillis());
    }

    private static void pruneExpiredFiles(long nowMillis) {
        File dir = directory;
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) {
            return;
        }
        WorldClock.Hold hold = WorldClock.hold();
        for (File file : files) {
            if (file != null && file.isFile() && isExpiredFileName(
                    file.getName(), nowMillis,
                    LostTalesConfig.chatAuditRetentionDays, hold)
                    && !file.delete()) {
                FMLLog.warning(
                        "[%s] Could not delete expired chat audit file %s",
                        LostTalesMetaData.MOD_ID, file.getName());
            }
        }
    }

    private static void closeWriter() {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException ignored) {
            }
            writer = null;
            writerFileName = null;
        }
    }

    private static String utcTimestamp(long atMillis) {
        return utcFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").format(
                new Date(atMillis));
    }

    private static String utcDay(long atMillis) {
        return utcFormat("yyyy-MM-dd").format(new Date(atMillis));
    }

    private static SimpleDateFormat utcFormat(String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format;
    }
}
