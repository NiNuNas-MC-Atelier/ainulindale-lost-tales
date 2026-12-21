package com.ninuna.losttales.chat;

import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

// Classifies by translation key, not text, so it works in any language.
public final class ChatSystemLineClassifier {
    public enum Kind {
        ACHIEVEMENT, DEATH, JOIN, LEAVE, OTHER
    }

    private static final String[] ACHIEVEMENT_KEYS = {
            "chat.type.achievement",
            "chat.type.achievement.taken",
            "chat.lotr.achievement",
            "chat.losttales.deed.done",
    };
    private static final String[] JOIN_KEYS = {
            "multiplayer.player.joined",
            "multiplayer.player.joined.renamed",
    };
    private static final String[] LEAVE_KEYS = {
            "multiplayer.player.left",
    };
    private static final String DEATH_KEY_PREFIX = "death.";
    private static final String[] OTHER_GLOBAL_KEYS = {
            "chat.type.announcement",
            "chat.type.text",
            // LOTR sends trader notices to every player, so they're shared, not console output.
            "lotr.travellingTrader.arrive",
            "lotr.travellingTrader.arriveMP",
            "lotr.travellingTrader.depart",
    };
    private static final String EMOTE_KEY = "chat.type.emote";
    private static final String WELCOME_KEY = "chat.losttales.welcome";
    public static final String WORLD_QUEST_BEGUN_KEY = "chat.losttales.quest.world.begun";
    private static final String ADMIN_NOTICE_KEY = "chat.type.admin";
    private static final String[] SILENT_MENTION_KEYS = ACHIEVEMENT_KEYS;

    private ChatSystemLineClassifier() {}

    public static ChatChannel classify(IChatComponent message) {
        if (message == null) {
            return null;
        }
        String key = translationKey(message);
        if (key == null) {
            return ChatChannel.CONSOLE;
        }
        ChatChannel announced = channelOf(kindOfKey(key));
        if (announced != null) {
            return announced;
        }
        if (contains(OTHER_GLOBAL_KEYS, key)) {
            return ChatChannel.GLOBAL;
        }
        if (WELCOME_KEY.equals(key) || WORLD_QUEST_BEGUN_KEY.equals(key)
                || EMOTE_KEY.equals(key)) {
            return ChatChannel.OOC;
        }
        return ChatChannel.CONSOLE;
    }

    public static ChatChannel channelOf(Kind kind) {
        if (kind == null) {
            return null;
        }
        switch (kind) {
            case ACHIEVEMENT:
            case DEATH:
                return ChatChannel.GLOBAL;
            case JOIN:
            case LEAVE:
                return ChatChannel.OOC;
            default:
                return null;
        }
    }

    public static Kind kindOf(IChatComponent message) {
        String key = translationKey(message);
        return key == null ? Kind.OTHER : kindOfKey(key);
    }

    private static Kind kindOfKey(String key) {
        if (contains(ACHIEVEMENT_KEYS, key)) {
            return Kind.ACHIEVEMENT;
        }
        if (key.startsWith(DEATH_KEY_PREFIX)) {
            return Kind.DEATH;
        }
        if (contains(JOIN_KEYS, key)) {
            return Kind.JOIN;
        }
        if (contains(LEAVE_KEYS, key)) {
            return Kind.LEAVE;
        }
        return Kind.OTHER;
    }

    public static boolean isAdminNotice(IChatComponent message) {
        return ADMIN_NOTICE_KEY.equals(translationKey(message));
    }

    public static String adminNoticeActor(IChatComponent message) {
        if (!isAdminNotice(message)) {
            return "";
        }
        Object[] arguments = ((ChatComponentTranslation)message).getFormatArgs();
        if (arguments == null || arguments.length == 0 || arguments[0] == null) {
            return "";
        }
        return arguments[0] instanceof IChatComponent
                ? ((IChatComponent)arguments[0]).getUnformattedText().trim()
                : String.valueOf(arguments[0]).trim();
    }

    public static boolean isMentionCueSilent(IChatComponent message) {
        String key = translationKey(message);
        return key != null && (contains(SILENT_MENTION_KEYS, key)
                || ADMIN_NOTICE_KEY.equals(key));
    }

    public static String translationKey(IChatComponent message) {
        if (!(message instanceof ChatComponentTranslation)) {
            return null;
        }
        String key = ((ChatComponentTranslation)message).getKey();
        return key == null || key.length() == 0 ? null : key;
    }

    private static boolean contains(String[] keys, String key) {
        for (String candidate : keys) {
            if (candidate.equals(key)) {
                return true;
            }
        }
        return false;
    }
}
