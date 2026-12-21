package com.ninuna.losttales.character.registry;

public final class CharacterChestTypeDefinition {

    private final String id;
    private final CharacterChestTypeRegistry.Shape shape;
    private final float size;

    CharacterChestTypeDefinition(String id, CharacterChestTypeRegistry.Shape shape, float size) {
        if (id == null || id.length() == 0 || shape == null || size < 0.0F) {
            throw new IllegalArgumentException("chest type fields must be valid");
        }
        this.id = id;
        this.shape = shape;
        this.size = size;
    }

    public String getId() {
        return this.id;
    }

    public CharacterChestTypeRegistry.Shape getShape() {
        return this.shape;
    }

    public float getSize() {
        return this.size;
    }

    public boolean isNone() {
        return this.shape == CharacterChestTypeRegistry.Shape.NONE;
    }
}
