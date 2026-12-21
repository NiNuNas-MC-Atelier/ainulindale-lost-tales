package com.ninuna.losttales.proxy;

import com.ninuna.losttales.util.LostTalesLog;

public final class ServerStep {

    private ServerStep() {}

    public static boolean run(String name, Runnable work) {
        try {
            work.run();
            return true;
        } catch (RuntimeException fault) {
            LostTalesLog.error(fault, "The server step %s failed, the steps after it still run",
                    name);
            return false;
        }
    }
}
