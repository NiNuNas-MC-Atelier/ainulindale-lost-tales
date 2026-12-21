package com.ninuna.losttales.quest;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;

public final class QuestStartProof {

    public enum Way {
        COMMAND,
        ITEM,
        TOUCH,
        CONVERSATION,
        CARD,
        LETTER
    }

    private final Way way;
    private final ItemStack stack;
    private final Entity creature;
    private final boolean block;
    private final int x;
    private final int y;
    private final int z;
    private final UUID author;

    private QuestStartProof(Way way, ItemStack stack, Entity creature,
                            boolean block, int x, int y, int z, UUID author) {
        this.way = way;
        this.stack = stack;
        this.creature = creature;
        this.block = block;
        this.x = x;
        this.y = y;
        this.z = z;
        this.author = author;
    }

    public static QuestStartProof command() {
        return new QuestStartProof(Way.COMMAND, null, null, false, 0, 0, 0, null);
    }

    public static QuestStartProof item(ItemStack held) {
        return new QuestStartProof(Way.ITEM, held, null, false, 0, 0, 0, null);
    }

    public static QuestStartProof touch(Entity creature) {
        return new QuestStartProof(Way.TOUCH, null, creature, false, 0, 0, 0, null);
    }

    public static QuestStartProof touch(int x, int y, int z) {
        return new QuestStartProof(Way.TOUCH, null, null, true, x, y, z, null);
    }

    public static QuestStartProof conversation() {
        return new QuestStartProof(Way.CONVERSATION, null, null, false, 0, 0, 0, null);
    }

    public static QuestStartProof card(UUID authorId) {
        return new QuestStartProof(Way.CARD, null, null, false, 0, 0, 0, authorId);
    }

    public static QuestStartProof letter(ItemStack letter) {
        return new QuestStartProof(Way.LETTER, letter, null, false, 0, 0, 0, null);
    }

    public Way getWay() {
        return this.way;
    }

    public ItemStack getStack() {
        return this.stack;
    }

    public Entity getCreature() {
        return this.creature;
    }

    public boolean isBlock() {
        return this.block;
    }

    public int getX() {
        return this.x;
    }

    public int getY() {
        return this.y;
    }

    public int getZ() {
        return this.z;
    }

    public UUID getAuthor() {
        return this.author;
    }
}
