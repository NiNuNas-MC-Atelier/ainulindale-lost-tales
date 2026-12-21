package com.ninuna.losttales.chat;

import java.util.Locale;

public enum ChatReportReason {
    SPAM,
    HARASSMENT,
    CHEATING,
    OTHER;

    public String langKey() {
        return "chat.losttales.report.reason." + name().toLowerCase(Locale.ROOT);
    }

    public static ChatReportReason fromOrdinal(int ordinal) {
        ChatReportReason[] reasons = values();
        return ordinal < 0 || ordinal >= reasons.length ? null : reasons[ordinal];
    }
}
