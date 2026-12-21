package com.ninuna.losttales.core;

import cpw.mods.fml.common.FMLLog;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.logging.log4j.Level;

// Every injected hook runs in a catch that sends the fault here, then the game carries on as if
// unpatched. Only each hook's first fault is logged with its stack trace, for the whole run. Needs
// nothing but FML's logger, since some guards run before Forge is set up.
public final class HookFaults {

    private static final Set<String> REPORTED = Collections.newSetFromMap(
            new ConcurrentHashMap<String, Boolean>());

    private HookFaults() {}

    public static void caught(String hook, Throwable fault) {
        String name = hook == null ? "an unnamed hook" : hook;
        if (!REPORTED.add(name)) {
            return;
        }
        try {
            FMLLog.log(Level.ERROR, fault, "[losttales] The hook %s failed, the game carries on"
                    + " there as if unpatched. Later faults are not logged.", name);
        } catch (Throwable unavailable) {
            // FML's logger isn't set up this early, but the fault is still caught.
        }
    }

    static boolean hasFailed(String hook) {
        return REPORTED.contains(hook);
    }

    static void forget() {
        REPORTED.clear();
    }
}
