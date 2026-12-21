package com.ninuna.losttales.progression;

public final class HourlyCap {
    private final int amount;
    private final boolean finishedQuestsPass;
    private final boolean firstFindsPass;

    public HourlyCap(int amount, boolean finishedQuestsPass, boolean firstFindsPass) {
        this.amount = Math.max(0, amount);
        this.finishedQuestsPass = finishedQuestsPass;
        this.firstFindsPass = firstFindsPass;
    }

    public int amount() {
        return this.amount;
    }

    public boolean finishedQuestsPass() {
        return this.finishedQuestsPass;
    }

    public boolean firstFindsPass() {
        return this.firstFindsPass;
    }
}
