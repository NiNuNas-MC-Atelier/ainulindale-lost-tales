package com.ninuna.losttales.armour;

import java.util.Random;

// Forge 1.7.10 fires the attack event twice per hit, so the second call gets the first roll.
final class BlowRoll {
    private Object target;
    private Object source;
    private boolean result;

    synchronized boolean misses(Object target, Object source, double chance, Random random) {
        if (target != null && target == this.target && source == this.source) {
            return this.result;
        }
        this.target = target;
        this.source = source;
        this.result = chance > 0.0D && random.nextDouble() < chance;
        return this.result;
    }

    synchronized void clear() {
        this.target = null;
        this.source = null;
        this.result = false;
    }
}
