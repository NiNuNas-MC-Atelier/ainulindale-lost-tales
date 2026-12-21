package com.ninuna.losttales.user;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public enum ELostTalesUser {
    //  LostTales - Team.
    NINUNA("NiNuNa", "42c208f1-bdde-445b-91f6-b76a3606f333",
            ELostTalesUserRecognition.TEAM),
    SCOSHER("Scosher", "d0269a66-bbce-4123-bbc4-472623201eda",
            ELostTalesUserRecognition.TEAM),
    BALARAUKO("Balarauko", "e1968bbb-813c-425a-998e-3f75e8aa1b68",
            ELostTalesUserRecognition.TEAM),
    CAPTAIN_CHEESE("captainCheese", "d36e696d-dbbe-48ed-a878-bc8eb480a29c",
            ELostTalesUserRecognition.TEAM),
    CEJY("Cejy", "fac280cc-c296-4f52-a100-675ac8d61177",
            ELostTalesUserRecognition.TEAM),

    //  LostTales - Community.


    //  Empty User - No Credits.
    NULL("", "", ELostTalesUserRecognition.NONE);

    private static final Map<UUID, ELostTalesUser> BY_UUID = index();

    private final String name;
    private final UUID uniqueId;
    private final ELostTalesUserRecognition recognition;

    ELostTalesUser(String name, String uuid,
                   ELostTalesUserRecognition recognition) {
        this.name = name;
        this.uniqueId = parse(uuid);
        this.recognition = recognition;
    }

    public String getName() {
        return name;
    }

    public UUID getUniqueId() {
        return uniqueId;
    }

    public ELostTalesUserRecognition getRecognition() {
        return recognition;
    }

    public static ELostTalesUser byUniqueId(UUID uniqueId) {
        ELostTalesUser user = uniqueId == null ? null : BY_UUID.get(uniqueId);
        return user == null ? NULL : user;
    }

    private static Map<UUID, ELostTalesUser> index() {
        Map<UUID, ELostTalesUser> index = new HashMap<UUID, ELostTalesUser>();
        for (ELostTalesUser user : values()) {
            if (user.uniqueId != null && !index.containsKey(user.uniqueId)) {
                index.put(user.uniqueId, user);
            }
        }
        return Collections.unmodifiableMap(index);
    }

    // A bad constant must not take the enum and the mod down.
    private static UUID parse(String uuid) {
        if (uuid == null || uuid.length() == 0) {
            return null;
        }
        try {
            return UUID.fromString(uuid);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }
}
