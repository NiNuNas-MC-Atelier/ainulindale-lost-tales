package com.ninuna.losttales.armour;

public final class ArmourSettings {
    public static final ArmourSettings SHIPPED = new ArmourSettings(0.05D, 0.2D, 0.025D, 0.05D);

    private final double lightSpeed;
    private final double heavyKnockback;
    private final double slowSmall;
    private final double slowLarge;

    public ArmourSettings(double lightSpeed, double heavyKnockback, double slowSmall,
                          double slowLarge) {
        this.lightSpeed = share(lightSpeed);
        this.heavyKnockback = share(heavyKnockback);
        this.slowSmall = share(slowSmall);
        this.slowLarge = share(slowLarge);
    }

    public static ArmourSettings ofPercent(double lightSpeed, double heavyKnockback,
                                           double slowSmall, double slowLarge) {
        return new ArmourSettings(lightSpeed / 100.0D, heavyKnockback / 100.0D,
                slowSmall / 100.0D, slowLarge / 100.0D);
    }

    private static double share(double value) {
        return value > 0.0D ? Math.min(1.0D, value) : 0.0D;
    }

    public double getLightSpeed() {
        return this.lightSpeed;
    }

    public double getHeavyKnockback() {
        return this.heavyKnockback;
    }

    public double getSlowSmall() {
        return this.slowSmall;
    }

    public double getSlowLarge() {
        return this.slowLarge;
    }

    public double slowOf(ArmourSlot slot) {
        return slot.isSmall() ? this.slowSmall : this.slowLarge;
    }
}
