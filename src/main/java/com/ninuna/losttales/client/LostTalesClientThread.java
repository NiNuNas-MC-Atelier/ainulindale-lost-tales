package com.ninuna.losttales.client;

import com.ninuna.losttales.client.character.CharacterClientTaskQueue;
import net.minecraft.client.Minecraft;

// FML fires connection events on the network thread, so anything touching textures or screens hops
// here first.
public final class LostTalesClientThread {

    private LostTalesClientThread() {}

    public static void run(Runnable task) {
        if (task == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.func_152345_ab()) {
            task.run();
        } else {
            CharacterClientTaskQueue.enqueue(task);
        }
    }
}
