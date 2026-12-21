package com.ninuna.losttales.compat.discord;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.HttpURLConnection;

// Java 8 refuses PATCH in setRequestMethod, so the method field is written directly, and for HTTPS
// on the wrapped delegate too.
final class DiscordHttpPatch {
    private static final String METHOD = "PATCH";
    private static final Field METHOD_FIELD = resolveMethodField();
    private static volatile Class<?> delegateOwner;
    private static volatile Field delegateField;

    private DiscordHttpPatch() {}

    static boolean isAvailable() {
        return METHOD_FIELD != null;
    }

    static void apply(HttpURLConnection connection)
            throws DiscordHttp.PatchUnsupportedException {
        if (connection == null) {
            throw new DiscordHttp.PatchUnsupportedException(
                    "no connection to patch");
        }
        if (METHOD_FIELD == null) {
            throw new DiscordHttp.PatchUnsupportedException(
                    "this JVM's HttpURLConnection has no settable method field");
        }
        try {
            Object delegate = delegateOf(connection);
            if (delegate instanceof HttpURLConnection) {
                METHOD_FIELD.set(delegate, METHOD);
            }
            METHOD_FIELD.set(connection, METHOD);
        } catch (IllegalAccessException exception) {
            throw new DiscordHttp.PatchUnsupportedException(
                    "the request method could not be set: " + exception);
        } catch (RuntimeException exception) {
            throw new DiscordHttp.PatchUnsupportedException(
                    "the request method could not be set: " + exception);
        }
        if (!METHOD.equals(connection.getRequestMethod())) {
            throw new DiscordHttp.PatchUnsupportedException(
                    "the connection did not take the method");
        }
    }

    private static Object delegateOf(HttpURLConnection connection)
            throws IllegalAccessException {
        Class<?> owner = connection.getClass();
        Field field;
        if (owner == delegateOwner) {
            field = delegateField;
        } else {
            field = findDelegateField(owner);
            delegateField = field;
            delegateOwner = owner;
        }
        return field == null ? null : field.get(connection);
    }

    private static Field findDelegateField(Class<?> owner) {
        for (Class<?> type = owner; type != null
                && type != HttpURLConnection.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())
                        || !HttpURLConnection.class.isAssignableFrom(
                                field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    return field;
                } catch (RuntimeException inaccessible) {
                    return null;
                }
            }
        }
        return null;
    }

    private static Field resolveMethodField() {
        try {
            Field field = HttpURLConnection.class.getDeclaredField("method");
            if (Modifier.isStatic(field.getModifiers())
                    || field.getType() != String.class) {
                return null;
            }
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            return null;
        } catch (RuntimeException inaccessible) {
            return null;
        }
    }
}
