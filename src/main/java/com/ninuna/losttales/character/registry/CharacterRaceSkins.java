package com.ninuna.losttales.character.registry;

public final class CharacterRaceSkins {
    private final String group;
    private final String name;
    private final String bodyTypeId;
    private final String texture;
    private final int count;

    public CharacterRaceSkins(String group, String name, String bodyTypeId,
                              String texture, int count) {
        this.group = group == null ? "" : group;
        this.name = name == null ? "" : name;
        this.bodyTypeId = bodyTypeId == null ? "" : bodyTypeId;
        this.texture = texture == null ? "" : texture;
        this.count = count;
    }

    public String getGroup() {
        return this.group;
    }

    public String getName() {
        return this.name;
    }

    public String getBodyTypeId() {
        return this.bodyTypeId;
    }

    public String getTexture() {
        return this.texture;
    }

    public int getCount() {
        return this.count;
    }
}
