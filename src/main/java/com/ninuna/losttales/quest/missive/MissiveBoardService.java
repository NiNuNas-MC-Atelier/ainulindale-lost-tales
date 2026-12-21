package com.ninuna.losttales.quest.missive;

import com.ninuna.losttales.block.tileentity.LostTalesTileEntityMissiveBoard;
import com.ninuna.losttales.compat.lotr.LotrContainerProtection;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.quickloot.LostTalesQuickLootInventoryHelper;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesMissiveBoardStatePacket;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

// Every request is checked against the world as it is now: reach, sight, the board, LOTR's banners,
// other mods' protection and the slot. Other watchers get the change through MissiveBoardWatches.
public final class MissiveBoardService {
    private MissiveBoardService() {}

    public static boolean open(EntityPlayerMP player,
                               LostTalesTileEntityMissiveBoard board) {
        if (player == null || board == null
                || !board.isUseableByPlayer(player)) {
            return false;
        }
        if (!LotrContainerProtection.mayOpen(player, board.getWorldObj(),
                board.xCoord, board.yCoord, board.zCoord)) {
            say(player, "chat.losttales.missive.protected");
            return false;
        }
        send(player, board, MissiveBoardStateReason.OPENED);
        return true;
    }

    public static void accept(EntityPlayerMP player, int dimensionId, int x,
                              int y, int z, int slot,
                              String expectedQuestId) {
        LostTalesTileEntityMissiveBoard board =
                resolve(player, dimensionId, x, y, z);
        if (board == null) {
            return;
        }
        if (slot < 0 || slot >= board.getSlotCount()) {
            answer(player, board, MissiveBoardStateReason.GONE);
            return;
        }
        ItemStack stack = board.getNotice(slot);
        MissiveBoardStateReason refusal =
                MissiveAcceptance.check(stack, expectedQuestId);
        if (refusal != null) {
            answer(player, board, refusal);
            return;
        }
        MissiveBoardStateReason outcome =
                MissiveAcceptance.start(player, stack);
        if (outcome == MissiveBoardStateReason.ACCEPTED) {
            board.removeNotice(slot);
            pop(player, board);
        }
        answer(player, board, outcome);
    }

    public static void handIn(EntityPlayerMP player, int dimensionId, int x,
                              int y, int z) {
        LostTalesTileEntityMissiveBoard board =
                resolve(player, dimensionId, x, y, z);
        if (board == null) {
            return;
        }
        int handedIn = com.ninuna.losttales.quest.LostTalesQuestManager
                .handInAtBoard(player);
        if (com.ninuna.losttales.quest.world.WorldQuests.deliverAtBoard(player)) {
            handedIn++;
        }
        if (handedIn > 0) {
            pop(player, board);
        }
        answer(player, board, handedIn > 0 ? MissiveBoardStateReason.HANDED_IN
                : MissiveBoardStateReason.NOTHING_TO_HAND_IN);
    }

    // The seal isn't checked, since taking only moves the letter. A letter without this world's
    // seal is refused where it would start a quest, so a bad letter can still be cleared off.
    public static void take(EntityPlayerMP player, int dimensionId, int x,
                            int y, int z, int slot, String expectedQuestId) {
        LostTalesTileEntityMissiveBoard board =
                resolve(player, dimensionId, x, y, z);
        if (board == null) {
            return;
        }
        ItemStack stack = slot >= 0 && slot < board.getSlotCount()
                ? board.getNotice(slot) : null;
        String questId = MissiveAcceptance.pageQuestId(stack);
        if (questId == null) {
            answer(player, board, MissiveBoardStateReason.GONE);
            return;
        }
        if (!questId.equals(expectedQuestId)) {
            answer(player, board, MissiveBoardStateReason.NOTICE_CHANGED);
            return;
        }
        ItemStack taken = stack.copy();
        taken.stackSize = 1;
        if (player.inventory.getFirstEmptyStack() < 0
                || !player.inventory.addItemStackToInventory(taken)) {
            answer(player, board, MissiveBoardStateReason.INVENTORY_FULL);
            return;
        }
        board.removeNotice(slot);
        player.inventory.markDirty();
        pop(player, board);
        answer(player, board, MissiveBoardStateReason.TAKEN);
    }

    public static void pin(EntityPlayerMP player, int dimensionId, int x,
                           int y, int z, int slot, String expectedQuestId) {
        LostTalesTileEntityMissiveBoard board =
                resolve(player, dimensionId, x, y, z);
        if (board == null) {
            return;
        }
        ItemStack stack = slot >= 0 && slot < player.inventory.mainInventory.length
                ? player.inventory.getStackInSlot(slot) : null;
        String questId = MissiveAcceptance.pageQuestId(stack);
        if (questId == null || !questId.equals(expectedQuestId)) {
            answer(player, board, MissiveBoardStateReason.LETTER_GONE);
            return;
        }
        if (!MissiveSeals.isGenuine(player.worldObj, stack)) {
            answer(player, board, MissiveBoardStateReason.DAMAGED);
            return;
        }
        MissiveBoardStateReason refusal = pinRefusal(MissivesTaken.refusal(
                player.worldObj, LostTalesMissiveNbt.readFromItemStack(stack)));
        if (refusal != null) {
            answer(player, board, refusal);
            return;
        }
        ItemStack posted = stack.copy();
        posted.stackSize = 1;
        if (!board.hasRoomForMissive() || !board.addMissive(posted)) {
            answer(player, board, MissiveBoardStateReason.BOARD_FULL);
            return;
        }
        player.inventory.decrStackSize(slot, 1);
        player.inventory.markDirty();
        pop(player, board);
        answer(player, board, MissiveBoardStateReason.PINNED);
    }

    static MissiveBoardStateReason pinRefusal(MissiveBoardStateReason taking) {
        if (taking == null) {
            return null;
        }
        return taking == MissiveBoardStateReason.NOT_NOW
                ? MissiveBoardStateReason.CANNOT_PIN : taking;
    }

    private static LostTalesTileEntityMissiveBoard resolve(
            final EntityPlayerMP player, final int dimensionId, final int x,
            final int y, final int z) {
        if (player == null || player.worldObj == null
                || player.worldObj.provider == null) {
            return null;
        }
        final World world = player.worldObj;
        final LostTalesTileEntityMissiveBoard[] found =
                new LostTalesTileEntityMissiveBoard[1];
        String refusal = refusal(new BoardSite() {
            @Override
            public boolean inPlayersWorld() {
                return world.provider.dimensionId == dimensionId;
            }

            @Override
            public boolean withinReach() {
                return LostTalesTileEntityMissiveBoard.isWithinReach(
                        player, x, y, z);
            }

            @Override
            public boolean inSight() {
                return world.blockExists(x, y, z)
                        && LostTalesQuickLootInventoryHelper.isInSight(
                                player, world, x, y, z);
            }

            @Override
            public boolean boardStands() {
                TileEntity tile = world.getTileEntity(x, y, z);
                found[0] = tile instanceof LostTalesTileEntityMissiveBoard
                        ? (LostTalesTileEntityMissiveBoard)tile : null;
                return found[0] != null;
            }

            @Override
            public boolean usable() {
                return found[0].isUseableByPlayer(player);
            }

            @Override
            public boolean bannerAllows() {
                return LotrContainerProtection.mayOpen(player, world, x, y, z);
            }

            @Override
            public boolean othersAllow() {
                return LostTalesQuickLootInventoryHelper.mayUseAsRightClick(
                        player, x, y, z, true);
            }
        });
        if (refusal != null) {
            say(player, refusal);
            return null;
        }
        return found[0];
    }

    interface BoardSite {
        boolean inPlayersWorld();

        boolean withinReach();

        boolean inSight();

        boolean boardStands();

        boolean usable();

        boolean bannerAllows();

        // Asked quietly, so it starts no quest.
        boolean othersAllow();
    }

    static String refusal(BoardSite site) {
        if (!site.inPlayersWorld()) {
            return "chat.losttales.missive.board_gone";
        }
        if (!site.withinReach()) {
            return "chat.losttales.missive.too_far";
        }
        if (!site.inSight()) {
            return "chat.losttales.missive.out_of_sight";
        }
        if (!site.boardStands()) {
            return "chat.losttales.missive.board_gone";
        }
        if (!site.usable()) {
            return "chat.losttales.missive.too_far";
        }
        if (!site.bannerAllows()) {
            return "chat.losttales.missive.protected";
        }
        if (!site.othersAllow()) {
            return "chat.losttales.missive.not_allowed";
        }
        return null;
    }

    public static LostTalesMissiveBoardStatePacket stateOf(
            LostTalesTileEntityMissiveBoard board,
            MissiveBoardStateReason reason) {
        long worldTime = board.getWorldObj() == null ? 0L
                : board.getWorldObj().getTotalWorldTime();
        long expiration = LostTalesConfig.getMissiveBoardNoticeExpirationTicks();
        int slots = Math.min(board.getSlotCount(),
                LostTalesMissiveBoardStatePacket.MAX_NOTICES);
        List<MissiveNotice> notices = new ArrayList<MissiveNotice>();
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = board.getNotice(slot);
            if (!MissiveAcceptance.isLetter(stack)) {
                continue;
            }
            LostTalesMissiveData missive = LostTalesMissiveNbt.readFromItemStack(stack);
            notices.add(new MissiveNotice(slot,
                    ticksLeft(missive, expiration, worldTime), missive));
        }
        int dimension = board.getWorldObj() == null
                || board.getWorldObj().provider == null ? 0
                : board.getWorldObj().provider.dimensionId;
        return new LostTalesMissiveBoardStatePacket(dimension, board.xCoord,
                board.yCoord, board.zCoord, reason,
                Math.max(0, Math.min(LostTalesMissiveBoardStatePacket.MAX_NOTICES,
                        LostTalesTileEntityMissiveBoard.getMaxAvailableMissives())),
                notices);
    }

    static long ticksLeft(LostTalesMissiveData missive, long expiration,
                          long worldTime) {
        return missive == null ? MissiveNotice.STAYS_UP
                : MissiveNotice.ticksLeft(missive.getGenerationWorldTime(),
                        expiration, worldTime);
    }

    static void send(EntityPlayerMP player,
                     LostTalesTileEntityMissiveBoard board,
                     MissiveBoardStateReason reason) {
        LostTalesMissiveBoardStatePacket state = stateOf(board, reason);
        LostTalesNetworkHandler.CHANNEL.sendTo(state, player);
        MissiveBoardWatches.watch(player.getUniqueID(),
                state.getDimensionId(), state.getX(), state.getY(),
                state.getZ(), state.getFingerprint());
    }

    private static void answer(EntityPlayerMP player,
                               LostTalesTileEntityMissiveBoard board,
                               MissiveBoardStateReason reason) {
        if (reason.isSaidInChat()) {
            say(player, reason.getMessageKey());
        }
        send(player, board, reason);
    }

    private static void pop(EntityPlayerMP player,
                            LostTalesTileEntityMissiveBoard board) {
        player.worldObj.playSoundEffect(board.xCoord + 0.5D,
                board.yCoord + 0.5D, board.zCoord + 0.5D, "random.pop",
                0.45F, 1.25F);
    }

    static void say(EntityPlayerMP player, String key) {
        if (player != null && key != null && key.length() > 0) {
            player.addChatMessage(new ChatComponentTranslation(key));
        }
    }
}
