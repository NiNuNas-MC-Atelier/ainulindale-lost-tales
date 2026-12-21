package com.ninuna.losttales.quest.missive;

import com.ninuna.losttales.item.ELostTalesItem;
import com.ninuna.losttales.network.packet.LostTalesMissiveCodec;
import com.ninuna.losttales.quest.QuestStartGate;
import com.ninuna.losttales.quest.QuestStartProof;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

public final class MissiveAcceptance {
    private MissiveAcceptance() {}

    public static boolean isLetter(ItemStack stack) {
        return stack != null && stack.stackSize > 0
                && stack.getItem() == ELostTalesItem.MISSIVE_LETTER.getItem();
    }

    public static String pageQuestId(ItemStack stack) {
        if (!isLetter(stack)) {
            return null;
        }
        LostTalesMissiveData missive = LostTalesMissiveNbt.readFromItemStack(stack);
        return missive != null && LostTalesMissiveCodec.fits(missive)
                ? missive.getQuestId() : "";
    }

    public static MissiveBoardStateReason check(ItemStack stack,
                                                String expectedQuestId) {
        if (!isLetter(stack)) {
            return MissiveBoardStateReason.GONE;
        }
        LostTalesMissiveData missive = LostTalesMissiveNbt.readFromItemStack(stack);
        if (missive == null || !missive.isValid()) {
            return MissiveBoardStateReason.DAMAGED;
        }
        String expected = expectedQuestId == null ? "" : expectedQuestId.trim();
        return expected.length() == 0 || !expected.equals(missive.getQuestId())
                ? MissiveBoardStateReason.NOTICE_CHANGED : null;
    }

    public static MissiveBoardStateReason start(EntityPlayerMP player,
                                                ItemStack letter) {
        LostTalesMissiveData missive = LostTalesMissiveNbt.readFromItemStack(letter);
        if (missive == null) {
            return MissiveBoardStateReason.DAMAGED;
        }
        MissiveBoardStateReason refusal = MissivesTaken.refusal(player.worldObj, missive);
        if (refusal != null) {
            return refusal;
        }
        return reasonFor(QuestStartGate.start(player, missive.getQuestId(),
                QuestStartProof.letter(letter)));
    }

    static MissiveBoardStateReason reasonFor(QuestStartGate.StartResult result) {
        switch (result) {
            case STARTED:
                return MissiveBoardStateReason.ACCEPTED;
            case UNPROVEN:
                return MissiveBoardStateReason.DAMAGED;
            case NOT_RECORDED:
                return MissiveBoardStateReason.NOT_NOW;
            case ALREADY_ACTIVE:
                return MissiveBoardStateReason.ALREADY_ACTIVE;
            case ALREADY_COMPLETED:
                return MissiveBoardStateReason.ALREADY_COMPLETED;
            case REQUIREMENTS_NOT_MET:
                return MissiveBoardStateReason.REQUIREMENTS;
            default:
                return MissiveBoardStateReason.REFUSED;
        }
    }
}
