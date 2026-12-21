package com.ninuna.losttales.progression.statue;

public final class ResetPrice {
    public static final int MOST = 1000000000;

    private ResetPrice() {}

    public static int of(int resets, int first, double factor) {
        if (first <= 0) {
            return 0;
        }
        double price = first * Math.pow(Math.max(1.0D, factor), Math.max(0, resets));
        return price >= MOST || Double.isInfinite(price) ? MOST : (int) Math.round(price);
    }
}
