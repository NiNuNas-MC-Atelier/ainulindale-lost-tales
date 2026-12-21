package com.ninuna.losttales.chat;

public final class ChatDeliveryMark {
    private ChatDeliveryMark() {}

    public enum State {
        NONE(0, ""),
        RETRYING(1, "gui.losttales.chat.delivery.retrying"),
        FAILED(2, "gui.losttales.chat.delivery.failed");

        private final int code;
        private final String langKey;

        State(int code, String langKey) {
            this.code = code;
            this.langKey = langKey;
        }

        public int code() {
            return this.code;
        }

        public String langKey() {
            return this.langKey;
        }

        public static State fromCode(int code) {
            for (State state : values()) {
                if (state.code == code) {
                    return state;
                }
            }
            return null;
        }
    }

    public enum Reason {
        NONE(0, ""),
        WAITING(1, "gui.losttales.chat.delivery.reason.waiting"),
        LIMITED(2, "gui.losttales.chat.delivery.reason.limited"),
        FAILING(3, "gui.losttales.chat.delivery.reason.failing"),
        REFUSED(4, "gui.losttales.chat.delivery.reason.refused"),
        GAVE_UP(5, "gui.losttales.chat.delivery.reason.gave_up"),
        WEBHOOK_OFF(6, "gui.losttales.chat.delivery.reason.webhook_off"),
        QUEUE_FULL(7, "gui.losttales.chat.delivery.reason.queue_full"),
        STOPPED(8, "gui.losttales.chat.delivery.reason.stopped");

        private final int code;
        private final String langKey;

        Reason(int code, String langKey) {
            this.code = code;
            this.langKey = langKey;
        }

        public int code() {
            return this.code;
        }

        public String langKey() {
            return this.langKey;
        }

        public static Reason fromCode(int code) {
            for (Reason reason : values()) {
                if (reason.code == code) {
                    return reason;
                }
            }
            return null;
        }
    }
}
