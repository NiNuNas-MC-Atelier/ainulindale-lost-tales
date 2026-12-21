package com.ninuna.losttales.block.tileentity;

import com.ninuna.losttales.block.ELostTalesBlock;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.item.ELostTalesItem;
import com.ninuna.losttales.quest.missive.LostTalesMissiveData;
import com.ninuna.losttales.quest.missive.LostTalesMissiveGenerator;
import com.ninuna.losttales.quest.missive.LostTalesMissiveNbt;
import com.ninuna.losttales.quest.missive.MissiveBoardWatches;
import com.ninuna.losttales.quest.missive.MissiveNotice;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;

public class LostTalesTileEntityMissiveBoard extends TileEntity {
    public static final int INVENTORY_SIZE = 9;
    public static final double REACH_SQ = 64.0D;
    private static final long EXPIRATION_CHECK_INTERVAL_TICKS = 1200L;

    private final ItemStack[] notices = new ItemStack[INVENTORY_SIZE];
    private long nextGenerationWorldTime;
    private int generationSequence;
    private long nextExpirationCheckWorldTime;

    @Override
    public void updateEntity() {
        if (this.worldObj == null || this.worldObj.isRemote) return;

        long worldTime = this.worldObj.getTotalWorldTime();
        this.expireOldMissives(worldTime);
        if (!LostTalesConfig.enableMissiveBoards) {
            return;
        }
        if (this.nextGenerationWorldTime <= 0L) {
            this.nextGenerationWorldTime = worldTime;
        }
        if (worldTime >= this.nextGenerationWorldTime) {
            this.generateScheduledMissives(worldTime);
        }
    }

    public int countAvailableMissives() {
        int count = 0;
        for (int slot = 0; slot < this.notices.length; slot++) {
            ItemStack stack = this.notices[slot];
            if (this.isMissiveLetter(stack)) {
                count++;
            }
        }
        return count;
    }

    public boolean hasRoomForMissive() {
        return this.getFirstEmptySlot() >= 0 && this.countAvailableMissives() < getMaxAvailableMissives();
    }

    public boolean addMissive(ItemStack stack) {
        if (!this.isMissiveLetter(stack) || !this.hasRoomForMissive()) return false;

        int slot = this.getFirstEmptySlot();
        if (slot < 0) return false;

        ItemStack copy = stack.copy();
        copy.stackSize = 1;
        this.notices[slot] = copy;
        this.markDirtyAndSync();
        return true;
    }

    private void generateScheduledMissives(long worldTime) {
        int available = this.countAvailableMissives();
        int most = getMaxAvailableMissives();
        if (available >= most || this.getFirstEmptySlot() < 0) {
            this.scheduleNextGeneration(worldTime);
            return;
        }

        int room = Math.min(most - available, this.getEmptySlotCount());
        int configuredMinBatch = Math.max(1, Math.min(INVENTORY_SIZE, LostTalesConfig.missiveBoardMinPostedPerCycle));
        int configuredMaxBatch = Math.max(configuredMinBatch, Math.min(INVENTORY_SIZE, LostTalesConfig.missiveBoardMaxPostedPerCycle));
        int maxBatch = Math.min(configuredMaxBatch, room);
        int minBatch = Math.min(configuredMinBatch, maxBatch);
        if (maxBatch <= 0) {
            this.scheduleNextGeneration(worldTime);
            return;
        }

        int toGenerate = minBatch;
        if (available < getMinAvailableMissives()) {
            toGenerate = maxBatch;
        } else if (maxBatch > minBatch) {
            toGenerate += this.worldObj.rand.nextInt(maxBatch - minBatch + 1);
        }

        int generated = 0;
        int attemptsRemaining = toGenerate * 3;
        while (generated < toGenerate && attemptsRemaining-- > 0 && this.hasRoomForMissive()) {
            ItemStack stack = LostTalesMissiveGenerator.createRandomMissiveLetter(
                    this.worldObj,
                    this.createBoardKey(),
                    worldTime,
                    this.generationSequence++,
                    this.worldObj.rand
            );
            if (stack != null && this.addMissive(stack)) {
                generated++;
            }
        }

        this.scheduleNextGeneration(worldTime);
    }

    private void expireOldMissives(long worldTime) {
        long expirationTicks = LostTalesConfig.getMissiveBoardNoticeExpirationTicks();
        if (expirationTicks <= 0L) {
            return;
        }
        if (this.nextExpirationCheckWorldTime > 0L && worldTime < this.nextExpirationCheckWorldTime) {
            return;
        }
        this.nextExpirationCheckWorldTime = worldTime + EXPIRATION_CHECK_INTERVAL_TICKS;

        boolean changed = false;
        for (int slot = 0; slot < this.notices.length; slot++) {
            ItemStack stack = this.notices[slot];
            if (!this.isMissiveLetter(stack)) {
                continue;
            }
            LostTalesMissiveData missive = LostTalesMissiveNbt.readFromItemStack(stack);
            if (missive == null || !missive.isValid()) {
                continue;
            }
            if (MissiveNotice.isPast(missive.getGenerationWorldTime(), expirationTicks, worldTime)) {
                this.notices[slot] = null;
                changed = true;
            }
        }

        if (changed) {
            this.markDirtyAndSync();
        }
    }

    private int getEmptySlotCount() {
        int count = 0;
        for (int slot = 0; slot < this.notices.length; slot++) {
            if (this.notices[slot] == null) {
                count++;
            }
        }
        return count;
    }

    private String createBoardKey() {
        int dimension = this.worldObj == null || this.worldObj.provider == null ? 0 : this.worldObj.provider.dimensionId;
        return "dim" + dimension + "_" + this.xCoord + "_" + this.yCoord + "_" + this.zCoord;
    }

    public int getFirstEmptySlot() {
        for (int slot = 0; slot < this.notices.length; slot++) {
            if (this.notices[slot] == null) {
                return slot;
            }
        }
        return -1;
    }

    private void scheduleNextGeneration(long currentWorldTime) {
        this.nextGenerationWorldTime = currentWorldTime + getGenerationIntervalTicks();
        this.markDirtyAndSync();
    }

    public static int getMaxAvailableMissives() {
        return Math.max(getMinAvailableMissives(),
                Math.min(INVENTORY_SIZE, LostTalesConfig.missiveBoardMaxAvailable));
    }

    static int getMinAvailableMissives() {
        return Math.max(0, Math.min(INVENTORY_SIZE, LostTalesConfig.missiveBoardMinAvailable));
    }

    static long getGenerationIntervalTicks() {
        return Math.max(1200L, (long) LostTalesConfig.missiveBoardGenerationIntervalTicks);
    }

    private boolean isMissiveLetter(ItemStack stack) {
        return stack != null && stack.getItem() == ELostTalesItem.MISSIVE_LETTER.getItem();
    }

    private void markDirtyAndSync() {
        this.markDirty();
        if (this.worldObj != null && !this.worldObj.isRemote) {
            MissiveBoardWatches.markChanged();
        }
    }

    public int getSlotCount() {
        return this.notices.length;
    }

    public ItemStack getNotice(int slot) {
        return slot >= 0 && slot < this.notices.length ? this.notices[slot] : null;
    }

    public void removeNotice(int slot) {
        if (slot < 0 || slot >= this.notices.length || this.notices[slot] == null) return;

        this.notices[slot] = null;
        this.markDirtyAndSync();
    }

    public boolean isUseableByPlayer(EntityPlayer player) {
        return player != null && this.worldObj != null
                && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this
                && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord)
                        == ELostTalesBlock.MISSIVE_BOARD.getBlock()
                && isWithinReach(player, this.xCoord, this.yCoord, this.zCoord);
    }

    public static boolean isWithinReach(EntityPlayer player, int x, int y, int z) {
        return player != null && player.getDistanceSq(
                x + 0.5D, y + 0.5D, z + 0.5D) <= REACH_SQ;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);

        this.nextGenerationWorldTime = nbt.getLong("NextGenerationWorldTime");
        this.generationSequence = Math.max(0, nbt.getInteger("GenerationSequence"));
        this.nextExpirationCheckWorldTime = nbt.getLong("NextExpirationCheckWorldTime");

        for (int slot = 0; slot < this.notices.length; slot++) {
            this.notices[slot] = null;
        }

        NBTTagList list = nbt.getTagList("Items", 10);
        int dropped = 0;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound itemTag = list.getCompoundTagAt(i);
            int slot = itemTag.getByte("Slot") & 255;
            if (slot >= 0 && slot < this.notices.length) {
                ItemStack stack = ItemStack.loadItemStackFromNBT(itemTag);
                if (this.isMissiveLetter(stack)) {
                    this.notices[slot] = stack;
                } else {
                    dropped++;
                }
            }
        }
        if (dropped > 0) {
            LostTalesLog.warning("The missive board at %s, %s, %s held %s stacks that are not"
                    + " missive letters. They were removed",
                    Integer.valueOf(this.xCoord), Integer.valueOf(this.yCoord),
                    Integer.valueOf(this.zCoord), Integer.valueOf(dropped));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);

        nbt.setLong("NextGenerationWorldTime", this.nextGenerationWorldTime);
        nbt.setInteger("GenerationSequence", this.generationSequence);
        nbt.setLong("NextExpirationCheckWorldTime", this.nextExpirationCheckWorldTime);

        NBTTagList list = new NBTTagList();
        for (int slot = 0; slot < this.notices.length; slot++) {
            ItemStack stack = this.notices[slot];
            if (stack != null) {
                NBTTagCompound itemTag = new NBTTagCompound();
                itemTag.setByte("Slot", (byte) slot);
                stack.writeToNBT(itemTag);
                list.appendTag(itemTag);
            }
        }
        nbt.setTag("Items", list);
    }
}
