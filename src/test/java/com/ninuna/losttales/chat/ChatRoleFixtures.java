package com.ninuna.losttales.chat;

public final class ChatRoleFixtures {
    public static final String OPERATOR_ID = "operator";
    public static final ChatAccountRole OPERATOR = catalogue().byId(OPERATOR_ID);

    private ChatRoleFixtures() {}

    public static int maskOf(ChatAccountRole... roles) {
        int mask = 0;
        for (ChatAccountRole role : roles) {
            mask |= role.bit();
        }
        return mask;
    }

    public static ChatRoleCatalog catalogue() {
        return ChatRoleConfig.parse(new String[] {ChatRoleConfig.DEFAULT_OPERATOR_ENTRY},
                null, ChatRoleConfig.SILENT);
    }
}
