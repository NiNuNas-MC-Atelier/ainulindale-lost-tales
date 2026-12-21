package com.ninuna.losttales.quest;

import com.ninuna.losttales.item.ELostTalesItem;
import com.ninuna.losttales.item.LostTalesItemQuestStarter;
import com.ninuna.losttales.quest.missive.MissiveSeal;
import com.ninuna.losttales.quest.missive.MissiveSeals;
import com.ninuna.losttales.quest.missive.MissiveWords;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.Constants;
import net.minecraft.world.World;

public final class QuestStarters {
    public static final String TAG_SEAL = "LostTalesQuestSeal";
    public static final String TAG_NONCE = "LostTalesQuestNonce";
    public static final String TAG_TITLE = "LostTalesQuestTitle";
    static final int MAX_TITLE_BYTES = 256;
    static final int NONCE_BYTES = 16;

    private QuestStarters() {}

    public static ItemStack create(World world, LostTalesQuestDefinition quest) {
        byte[] key = MissiveSeals.keyOf(world);
        if (key == null || quest == null) {
            return null;
        }
        byte[] nonce = new byte[NONCE_BYTES];
        new SecureRandom().nextBytes(nonce);
        byte[] seal = MissiveSeal.signBytes(key, content(quest.getId(), nonce));
        if (seal == null) {
            return null;
        }
        ItemStack stack = new ItemStack(ELostTalesItem.QUEST_STARTER.getItem());
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(QuestStartGate.TAG_QUEST_ID, quest.getId());
        tag.setByteArray(TAG_NONCE, nonce);
        tag.setByteArray(TAG_SEAL, seal);
        String title = carriedTitle(quest);
        if (title.length() > 0) {
            tag.setString(TAG_TITLE, title);
        }
        stack.setTagCompound(tag);
        return stack;
    }

    static String carriedTitle(LostTalesQuestDefinition quest) {
        if (quest == null || quest.isBundled()
                || MissiveWords.isMissive(quest.getWords())) {
            return "";
        }
        String title = quest.getTitle() == null ? "" : quest.getTitle().trim();
        return LostTalesQuestShareResolver.fitBytes(title, MAX_TITLE_BYTES);
    }

    public static boolean isStarter(ItemStack stack) {
        return stack != null && stack.getItem() instanceof LostTalesItemQuestStarter;
    }

    public static String questIdOf(ItemStack stack) {
        NBTTagCompound tag = isStarter(stack) ? stack.getTagCompound() : null;
        String questId = tag == null ? "" : tag.getString(QuestStartGate.TAG_QUEST_ID).trim();
        return LostTalesQuestIds.fits(questId) ? questId : "";
    }

    public static String titleOf(ItemStack stack) {
        String questId = questIdOf(stack);
        if (questId.length() == 0) {
            return "";
        }
        String carried = LostTalesQuestShareResolver.fitBytes(
                stack.getTagCompound().getString(TAG_TITLE).trim(), MAX_TITLE_BYTES);
        String key = LostTalesQuestWords.isKeySafe(questId)
                ? LostTalesQuestWords.titleKey(questId) : "";
        return title(questId, carried, key.length() > 0 && StatCollector.canTranslate(key)
                ? StatCollector.translateToLocal(key) : "");
    }

    static String title(String questId, String carried, String line) {
        if (carried != null && carried.length() > 0) {
            return carried;
        }
        return line != null && line.length() > 0 ? line : questId;
    }

    static byte[] nonceOf(ItemStack stack) {
        NBTTagCompound tag = isStarter(stack) ? stack.getTagCompound() : null;
        return tag == null || !tag.hasKey(TAG_NONCE, Constants.NBT.TAG_BYTE_ARRAY) ? null
                : tag.getByteArray(TAG_NONCE);
    }

    public static boolean isGenuine(World world, ItemStack stack) {
        NBTTagCompound tag = isStarter(stack) ? stack.getTagCompound() : null;
        if (tag == null || !tag.hasKey(TAG_SEAL, Constants.NBT.TAG_BYTE_ARRAY)
                || !tag.hasKey(TAG_NONCE, Constants.NBT.TAG_BYTE_ARRAY)) {
            return false;
        }
        byte[] key = MissiveSeals.keyOf(world);
        return key != null && MissiveSeal.verifiesBytes(key,
                content(tag.getString(QuestStartGate.TAG_QUEST_ID),
                        tag.getByteArray(TAG_NONCE)),
                tag.getByteArray(TAG_SEAL));
    }

    static byte[] content(String questId, byte[] nonce) {
        byte[] id = ("starter\u0000" + (questId == null ? "" : questId) + "\u0000")
                .getBytes(StandardCharsets.UTF_8);
        byte[] all = new byte[id.length + (nonce == null ? 0 : nonce.length)];
        System.arraycopy(id, 0, all, 0, id.length);
        if (nonce != null) {
            System.arraycopy(nonce, 0, all, id.length, nonce.length);
        }
        return all;
    }
}
