package com.ninuna.losttales.character.registry;

public enum CharacterBody {
    HUMAN("human", CharacterBodyModelRegistry.LOTR_HUMAN, 1.80F, 1.0F, 1.0F, 0),
    ELF("elf", CharacterBodyModelRegistry.LOTR_ELF, 1.80F, 1.0F, 0.96F, 0),
    DWARF("dwarf", CharacterBodyModelRegistry.LOTR_DWARF, 1.50F, 0.8125F, 1.12F, -2),
    HOBBIT("hobbit", CharacterBodyModelRegistry.LOTR_HOBBIT, 1.20F, 0.75F, 1.34F, -5),
    ORC("orc", CharacterBodyModelRegistry.LOTR_ORC, 1.55F, 0.85F, 1.08F, -2),
    URUK("uruk", CharacterBodyModelRegistry.LOTR_URUK, 1.80F, 1.0F, 1.05F, -2);

    private final String word;
    private final String modelId;
    private final float height;
    private final float rendererScale;
    private final float previewScale;
    private final int previewOffset;

    CharacterBody(String word, String modelId, float height, float rendererScale,
                  float previewScale, int previewOffset) {
        this.word = word;
        this.modelId = modelId;
        this.height = height;
        this.rendererScale = rendererScale;
        this.previewScale = previewScale;
        this.previewOffset = previewOffset;
    }

    public String getWord() {
        return this.word;
    }

    public String getOwnRaceId() {
        return "losttales:" + this.word;
    }

    public String getModelId() {
        return this.modelId;
    }

    public String getAccountSkinModelId() {
        return this == HUMAN ? CharacterBodyModelRegistry.LOSTTALES_PLAYER : this.modelId;
    }

    public float getHeight() {
        return this.height;
    }

    public float rendererScale(float height) {
        return height == this.height ? this.rendererScale
                : this.rendererScale * height / this.height;
    }

    public float previewScale(float height) {
        return height == this.height ? this.previewScale
                : this.previewScale * this.height / height;
    }

    public int getPreviewOffset() {
        return this.previewOffset;
    }

    public static CharacterBody fromWord(String word) {
        for (CharacterBody body : values()) {
            if (body.word.equals(word)) {
                return body;
            }
        }
        return null;
    }
}
