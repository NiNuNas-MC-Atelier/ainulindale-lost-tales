package com.ninuna.losttales.accessory.effect;

final class AccessoryEffectState {

    static final long TICKS_BETWEEN_CHANGES = 20L;

    private String worn = "";
    private String sent = "";
    private long sequence;
    private long lastChangeAt;

    void wear(String definitionId) {
        this.worn = definitionId == null ? "" : definitionId;
    }

    String worn() {
        return this.worn;
    }

    String sent() {
        return this.sent;
    }

    long sequence() {
        return this.sequence;
    }

    boolean takeChange(long now) {
        if (this.worn.equals(this.sent)) {
            return false;
        }
        if (this.sequence > 0L && now - this.lastChangeAt < TICKS_BETWEEN_CHANGES) {
            return false;
        }
        tell(now);
        return true;
    }

    boolean takeRemoval(long now) {
        this.worn = "";
        if (this.sent.length() == 0) {
            return false;
        }
        tell(now);
        return true;
    }

    private void tell(long now) {
        this.sent = this.worn;
        this.sequence++;
        if (this.sequence <= 0L) {
            throw new IllegalStateException("accessory effect sequence exhausted");
        }
        this.lastChangeAt = now;
    }
}
