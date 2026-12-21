package com.ninuna.losttales.client.settings;

import com.ninuna.losttales.client.diagnostics.LostTalesClientDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

final class OptionField {
    private final Field field;

    private OptionField(Field field) {
        this.field = field;
    }

    static OptionField find(Class<?> owner, String key, Class<?>... types) {
        Field found;
        try {
            found = owner.getField(key);
        } catch (NoSuchFieldException missing) {
            unavailable(owner, key, missing);
            return null;
        }
        int modifiers = found.getModifiers();
        boolean typed = false;
        for (Class<?> type : types) {
            typed |= found.getType() == type;
        }
        if (!Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers)
                || !typed) {
            unavailable(owner, key, new IllegalStateException(
                    "unexpected field " + found.toGenericString()));
            return null;
        }
        return new OptionField(found);
    }

    private static void unavailable(Class<?> owner, String key,
                                    Exception why) {
        LostTalesClientDiagnostics.warnOnce("settings-field-" + key,
                "Settings skips " + key + ": " + owner.getSimpleName()
                        + " has no option field with that name and type",
                why);
    }

    boolean getBoolean() {
        try {
            return this.field.getBoolean(null);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    void setBoolean(boolean on) {
        try {
            this.field.setBoolean(null, on);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    double getNumber() {
        try {
            return ((Number)this.field.get(null)).doubleValue();
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    void setNumber(double value) {
        try {
            Class<?> type = this.field.getType();
            if (type == int.class) {
                this.field.setInt(null, (int)Math.round(value));
            } else if (type == float.class) {
                this.field.setFloat(null, (float)value);
            } else {
                this.field.setDouble(null, value);
            }
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    String getString() {
        try {
            Object value = this.field.get(null);
            return value == null ? "" : value.toString();
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    void setString(String text) {
        try {
            this.field.set(null, text == null ? "" : text);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }
}
