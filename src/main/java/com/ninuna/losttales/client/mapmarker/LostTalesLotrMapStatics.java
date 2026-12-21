package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import lotr.client.gui.LOTRGuiMap;

// LOTR keeps zoom, size and widgets in static fields, so each map page puts its own in before
// drawing. Two open maps keep their own zoom.
public final class LostTalesLotrMapStatics {
    private static final String[] NAMES = {
            "fullscreen", "mapWidth", "mapHeight",
            "mapXMin", "mapXMax", "mapYMin", "mapYMax",
            "mapXMin_W", "mapXMax_W", "mapYMin_W", "mapYMax_W",
            "mapWidgets", "zoomPower", "zoomTicksMax",
            "currentRegion", "prevRegion", "currentFactionList"};

    private static Field[] fields;
    private static boolean resolved;
    private static LostTalesLotrMapStatics standing;

    private final Object[] values = new Object[NAMES.length];
    private boolean kept;

    void enter() {
        synchronized (LostTalesLotrMapStatics.class) {
            if (standing == this || !resolve()) {
                return;
            }
            if (standing != null) {
                standing.keep();
            }
            if (this.kept) {
                put();
            }
            standing = this;
        }
    }

    void leave() {
        synchronized (LostTalesLotrMapStatics.class) {
            if (standing == this) {
                standing = null;
            }
            this.kept = false;
        }
    }

    public static synchronized void clear() {
        standing = null;
    }

    private void keep() {
        try {
            for (int index = 0; index < fields.length; index++) {
                Object value = fields[index].get(null);
                // Lists are kept by their contents, since LOTR refills the same list for each map.
                this.values[index] = value instanceof List
                        ? new ArrayList<Object>((List<?>)value) : value;
            }
            this.kept = true;
        } catch (IllegalAccessException unreadable) {
            this.kept = false;
        }
    }

    @SuppressWarnings("unchecked")
    private void put() {
        try {
            for (int index = 0; index < fields.length; index++) {
                Object value = this.values[index];
                Object current = fields[index].get(null);
                if (value instanceof List && current instanceof List) {
                    List<Object> list = (List<Object>)current;
                    list.clear();
                    list.addAll((List<?>)value);
                } else {
                    fields[index].set(null, value);
                }
            }
        } catch (IllegalAccessException unwritable) {
            FMLLog.warning("[%s] Could not restore a map's own zoom: %s",
                    LostTalesMetaData.MOD_ID, unwritable.toString());
        }
    }

    private static boolean resolve() {
        if (resolved) {
            return fields != null;
        }
        resolved = true;
        try {
            Field[] found = new Field[NAMES.length];
            for (int index = 0; index < NAMES.length; index++) {
                Field field = LOTRGuiMap.class.getDeclaredField(NAMES[index]);
                if (!Modifier.isStatic(field.getModifiers())
                        || Modifier.isFinal(field.getModifiers())) {
                    throw new NoSuchFieldException(NAMES[index]);
                }
                field.setAccessible(true);
                found[index] = field;
            }
            fields = found;
        } catch (NoSuchFieldException missing) {
            FMLLog.warning("[%s] LOTR's map has no field %s, so maps open at the same time"
                    + " share their zoom", LostTalesMetaData.MOD_ID,
                    missing.getMessage());
        } catch (SecurityException refused) {
            FMLLog.warning("[%s] Could not reach LOTR's map fields, so maps open at the same"
                    + " time share their zoom", LostTalesMetaData.MOD_ID);
        }
        return fields != null;
    }
}
