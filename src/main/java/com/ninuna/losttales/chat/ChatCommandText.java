package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

// Never shows config values or Discord ids, since they can be secrets.
public final class ChatCommandText {
    public static final int MAX_LENGTH = 256;
    private static final String ELIDED = "...";
    public static final List<String> CONFIG_NAMES =
            Collections.unmodifiableList(Arrays.asList("config", "cfg"));
    public static final List<String> SECRET_NAMES =
            Collections.unmodifiableList(Arrays.asList(
                    "login", "l", "log", "register", "reg", "unregister",
                    "unreg", "changepassword", "changepw", "cp", "password",
                    "passwd", "pass", "auth", "2fa", "totp", "r", "reply",
                    "pm", "m", "message", "whisper", "mail"));
    public static final List<String> LOGIN_NAMES =
            Collections.unmodifiableList(Arrays.asList(
                    "login", "l", "log", "register", "reg", "unregister",
                    "unreg", "changepassword", "changepw", "cp", "password",
                    "passwd", "pass", "auth", "2fa", "totp"));
    public static final int MAX_MUTED_NAMES = 64;
    public static final List<String> PRIVATE_MESSAGE_NAMES =
            Collections.unmodifiableList(Arrays.asList("tell", "w", "msg"));
    public static final int MAX_LISTED_NAMES = 64;
    public static final int MAX_NAME_LENGTH = 32;

    private static volatile List<String> serverNames = Collections.emptyList();
    private static volatile List<String> mutedNames = Collections.emptyList();

    private ChatCommandText() {}

    public static void installMutedNames(List<String> names) {
        mutedNames = names == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(names));
    }

    public static List<String> mutedNames() {
        return mutedNames;
    }

    public static List<String> parseMutedNames(String[] lines,
                                               List<String> warnings) {
        List<String> names = new ArrayList<String>();
        if (lines == null) {
            return names;
        }
        for (String line : lines) {
            String name = line == null ? "" : line.trim();
            if (name.startsWith("/")) {
                name = name.substring(1).trim();
            }
            name = name.toLowerCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            if (!isValidName(name)) {
                warn(warnings, "Muted command '" + line + "' is not a command name (no spaces"
                        + " or formatting, up to " + MAX_NAME_LENGTH
                        + " letters), skipped");
            } else if (LOGIN_NAMES.contains(name)) {
                warn(warnings, "Muted command '" + line + "' is a login or password command,"
                        + " which can never be muted, skipped");
            } else if (names.size() >= MAX_MUTED_NAMES) {
                warn(warnings, "Muted command '" + line + "' is past the limit of "
                        + MAX_MUTED_NAMES + " commands, skipped");
            } else if (!names.contains(name)) {
                names.add(name);
            }
        }
        return names;
    }

    public static boolean isMutedCommand(String name, List<String> aliases,
                                         Collection<String> muted) {
        if (muted == null || muted.isEmpty()) {
            return false;
        }
        String own = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        if (isKnownBy(LOGIN_NAMES, own, aliases)) {
            return false;
        }
        if (muted.contains(own)) {
            return true;
        }
        if (aliases != null) {
            for (String alias : aliases) {
                if (alias != null && muted.contains(
                        alias.trim().toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void installServerNames(List<String> names) {
        serverNames = names == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(names));
    }

    public static List<String> serverNames() {
        return serverNames;
    }

    public static void resetServerNames() {
        serverNames = Collections.emptyList();
        mutedNames = Collections.emptyList();
    }

    public static List<String> parseNames(String[] lines, List<String> warnings) {
        List<String> names = new ArrayList<String>();
        if (lines == null) {
            return names;
        }
        for (String line : lines) {
            String name = line == null ? "" : line.trim();
            if (name.startsWith("/")) {
                name = name.substring(1).trim();
            }
            name = name.toLowerCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            if (!isValidName(name)) {
                warn(warnings, "Private command '" + line + "' is not a command name (no spaces"
                        + " or formatting, up to " + MAX_NAME_LENGTH
                        + " letters), skipped");
            } else if (names.size() >= MAX_LISTED_NAMES) {
                warn(warnings, "Private command '" + line + "' is past the limit of "
                        + MAX_LISTED_NAMES + " commands, skipped");
            } else if (!names.contains(name) && !SECRET_NAMES.contains(name)) {
                names.add(name);
            }
        }
        return names;
    }

    public static boolean isValidName(String name) {
        if (name == null || name.isEmpty() || name.length() > MAX_NAME_LENGTH
                || !name.equals(name.toLowerCase(Locale.ROOT))) {
            return false;
        }
        for (int index = 0; index < name.length(); index++) {
            char each = name.charAt(index);
            if (Character.isWhitespace(each) || Character.isISOControl(each)
                    || each == '\u00a7' || each == '/') {
                return false;
            }
        }
        return true;
    }

    private static void warn(List<String> warnings, String message) {
        if (warnings != null) {
            warnings.add(message);
        }
    }

    public static String describeTyped(String typed, Collection<String> listed) {
        String line = typed == null ? "" : typed.trim();
        if (line.startsWith("/")) {
            line = line.substring(1).trim();
        }
        if (line.isEmpty()) {
            return "";
        }
        String[] words = line.split("\\s+");
        String[] arguments = new String[words.length - 1];
        System.arraycopy(words, 1, arguments, 0, arguments.length);
        return describe(words[0], null, arguments, listed);
    }

    public static String describe(String commandName, List<String> aliases,
                                  String[] args, Collection<String> listed) {
        String name = commandName == null ? "" : commandName.trim().toLowerCase(Locale.ROOT);
        List<String> kept = new ArrayList<String>();
        String[] arguments = args == null ? new String[0] : args;
        if (isSecret(name, aliases, listed)) {
            if (arguments.length > 0) {
                kept.add(ELIDED);
            }
        } else if (isKnownBy(PRIVATE_MESSAGE_NAMES, name, aliases)) {
            if (arguments.length > 0) {
                kept.add(arguments[0]);
            }
            if (arguments.length > 1) {
                kept.add(ELIDED);
            }
        } else if (name.equals("losttales") && arguments.length > 0
                && CONFIG_NAMES.contains(arguments[0].toLowerCase(Locale.ROOT))) {
            keepFirst(kept, arguments, 4);
        } else if (name.equals("losttales") && arguments.length > 0
                && arguments[0].equalsIgnoreCase("discord")) {
            keepFirst(kept, arguments, 3);
        } else {
            Collections.addAll(kept, arguments);
        }
        StringBuilder line = new StringBuilder("/").append(name);
        for (String argument : kept) {
            line.append(' ').append(argument);
        }
        if (line.length() > MAX_LENGTH) {
            line.setLength(MAX_LENGTH - ELIDED.length());
            line.append(ELIDED);
        }
        return line.toString();
    }

    private static void keepFirst(List<String> kept, String[] arguments, int count) {
        for (int index = 0; index < arguments.length && index < count; index++) {
            kept.add(arguments[index]);
        }
        if (arguments.length > count) {
            kept.add(ELIDED);
        }
    }

    private static boolean isSecret(String name, List<String> aliases,
                                    Collection<String> listed) {
        if (isSecretName(name, listed)) {
            return true;
        }
        if (aliases != null) {
            for (String alias : aliases) {
                if (alias != null && isSecretName(
                        alias.trim().toLowerCase(Locale.ROOT), listed)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isKnownBy(List<String> names, String name,
                                     List<String> aliases) {
        if (names.contains(name)) {
            return true;
        }
        if (aliases != null) {
            for (String alias : aliases) {
                if (alias != null && names.contains(
                        alias.trim().toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isSecretName(String name, Collection<String> listed) {
        return SECRET_NAMES.contains(name) || (listed != null && listed.contains(name));
    }
}
