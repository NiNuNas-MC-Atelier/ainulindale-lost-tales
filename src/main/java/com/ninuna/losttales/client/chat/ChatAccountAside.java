package com.ninuna.losttales.client.chat;

public final class ChatAccountAside {
    private ChatAccountAside() {}

    public static String suffix(String name, String account, boolean character) {
        String shownName = name == null ? "" : name.trim();
        String shownAccount = account == null ? "" : account.trim();
        if (!character || shownName.length() == 0 || shownAccount.length() == 0
                || shownName.equalsIgnoreCase(shownAccount)) {
            return "";
        }
        return " (" + shownAccount + ")";
    }
}
