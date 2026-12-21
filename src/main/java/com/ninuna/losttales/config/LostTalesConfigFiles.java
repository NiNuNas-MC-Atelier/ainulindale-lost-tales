package com.ninuna.losttales.config;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.io.File;

// config/losttales/client: client.cfg, third-person.cfg, camera_presets/, chat/, map_markers.txt,
// windows/, views/, hud_layouts/, motion/
// config/losttales/server: server.cfg, roles.cfg, channels.cfg and the server's content folders
// (quests/, skills/, deeds/, races/ and so on)
// A client never reads the server folder of someone else's server, and a dedicated server never
// creates the client folder.
public final class LostTalesConfigFiles {
    public static final String FOLDER = LostTalesMetaData.MOD_ID;
    public static final String CLIENT_FOLDER = "client";
    public static final String SERVER_FOLDER = "server";

    public static final String CLIENT_OPTIONS = "client.cfg";
    public static final String SERVER_OPTIONS = "server.cfg";
    public static final String ROLES_OPTIONS = "roles.cfg";
    public static final String CHANNELS_OPTIONS = "channels.cfg";
    public static final String CAMERA_OPTIONS = "third-person.cfg";
    public static final String CAMERA_PRESETS = "camera_presets";
    public static final String HUD_LAYOUTS = "hud_layouts";
    public static final String WINDOW_LAYOUTS = "windows";
    public static final String CHAT_EMOJIS = "chat/emojis";
    public static final String CHAT_IGNORES = "chat/ignores";
    public static final String CHAT_PROFANITY = "chat/profanity.txt";
    public static final String CHAT_READ_MARKS = "chat/read_marks";
    public static final String CHAT_DRAFTS = "chat/drafts";
    public static final String CHAT_PRESENCE = "chat/statuses";
    public static final String MAP_MARKERS = "map_markers.txt";

    private LostTalesConfigFiles() {}

    public static File directory(File modConfigDirectory) {
        if (modConfigDirectory == null) {
            throw new IllegalArgumentException("modConfigDirectory is required");
        }
        return ensured(new File(modConfigDirectory, FOLDER));
    }

    public static File clientDirectory(File modConfigDirectory) {
        return ensured(new File(directory(modConfigDirectory), CLIENT_FOLDER));
    }

    public static File serverDirectory(File modConfigDirectory) {
        return ensured(new File(directory(modConfigDirectory), SERVER_FOLDER));
    }

    public static File clientFile(File modConfigDirectory, String name) {
        return new File(clientDirectory(modConfigDirectory), name);
    }

    public static File serverFile(File modConfigDirectory, String name) {
        return new File(serverDirectory(modConfigDirectory), name);
    }

    public static File clientOptions(File modConfigDirectory) {
        return clientFile(modConfigDirectory, CLIENT_OPTIONS);
    }

    public static File serverOptions(File modConfigDirectory) {
        return serverFile(modConfigDirectory, SERVER_OPTIONS);
    }

    public static File rolesOptions(File modConfigDirectory) {
        return serverFile(modConfigDirectory, ROLES_OPTIONS);
    }

    public static File channelsOptions(File modConfigDirectory) {
        return serverFile(modConfigDirectory, CHANNELS_OPTIONS);
    }

    private static File ensured(File folder) {
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            try {
                FMLLog.info("[%s] Could not create the config folder %s",
                        LostTalesMetaData.MOD_ID, folder.getAbsolutePath());
            } catch (RuntimeException unavailable) {
                // No FML log outside the game.
            }
        }
        return folder;
    }
}
