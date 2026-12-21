package com.ninuna.losttales.storage;

import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.common.util.Constants;

// Invitations, cooldowns, character retention and timed missives use the machine's clock, so a
// clock set forward would make them all due at once.
// A jump of more than a day is logged and held. Anything that would destroy data inside it waits
// for /losttales clock accept.
// A clock more than a day behind is logged and can be accepted too.
public final class WorldClock {

    public static final long JUMP_MILLIS = 24L * 60L * 60L * 1000L;
    static final long CHECK_EVERY_TICKS = 1200L;

    public interface Hold {
        boolean holds(long dueAt);
    }

    public static final Hold NONE = new Hold() {
        @Override
        public boolean holds(long dueAt) {
            return false;
        }
    };

    private static volatile Store current;
    private static long ticks;

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.END) {
            return;
        }
        if (++ticks < CHECK_EVERY_TICKS) {
            return;
        }
        ticks = 0L;
        observe(MinecraftServer.getServer());
    }

    public static void reset() {
        current = null;
        ticks = 0L;
    }

    // Runs on server start before anything can expire, then once a minute. The first look saves at
    // once, so a crash before the next autosave finds no stop mark.
    public static void observe(MinecraftServer server) {
        World world = server == null ? null : server.worldServerForDimension(0);
        Store store = store(world);
        if (store == null) {
            return;
        }
        current = store;
        Look look = store.observe(System.currentTimeMillis());
        report(look);
        if (look.getCleanStop() != 0L) {
            world.mapStorage.saveAllData();
        }
    }

    public static void stopped(MinecraftServer server) {
        Store store = store(server);
        if (store == null) {
            return;
        }
        current = store;
        report(store.stop(System.currentTimeMillis()));
    }

    public static Hold hold() {
        Store store = current;
        return store == null ? NONE : hold(store, System.currentTimeMillis());
    }

    static Hold hold(Store store, long now) {
        report(store.observe(now));
        return store;
    }

    private static void report(Look look) {
        if (look.isJump()) {
            LostTalesLog.warning("The server's clock reads %s, %s later than the last time this"
                    + " world saw (%s), either while running or after a crash. Anything that"
                    + " would delete data waits until an operator runs /losttales clock accept."
                    + " Deleted characters are not purged, and chat audit files and last-seen"
                    + " times are kept until then.",
                    format(look.getTo()), describe(look.getTo() - look.getFrom()),
                    format(look.getFrom()));
        }
        if (look.isNewlyBehind()) {
            LostTalesLog.warning("The server's clock reads %s, %s earlier than the latest time"
                    + " this world saw (%s). Nothing expires early, and later jumps are"
                    + " measured from that latest time. If the clock is right, an operator can"
                    + " run /losttales clock accept to use it.",
                    format(look.getTo()), describe(look.getFrom() - look.getTo()),
                    format(look.getFrom()));
        }
    }

    public static Store store(MinecraftServer server) {
        return server == null ? null : store(server.worldServerForDimension(0));
    }

    public static Store store(World world) {
        MapStorage storage = world == null ? null : world.mapStorage;
        if (storage == null) {
            return null;
        }
        Store store = (Store)storage.loadData(Store.class, Store.DATA_NAME);
        if (store == null) {
            store = new Store(Store.DATA_NAME);
            storage.setData(Store.DATA_NAME, store);
        }
        return store;
    }

    public static String format(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(millis));
    }

    static String describe(long millis) {
        long hours = Math.max(0L, millis) / (60L * 60L * 1000L);
        return (hours / 24L) + " days " + (hours % 24L) + " hours";
    }

    public static final class Look {
        static final Look NOTHING = new Look(0L, 0L, false, 0L, false);

        private final long from;
        private final long to;
        private final boolean jump;
        private final long cleanStop;
        private final boolean newlyBehind;

        Look(long from, long to, boolean jump, long cleanStop, boolean newlyBehind) {
            this.from = from;
            this.to = to;
            this.jump = jump;
            this.cleanStop = cleanStop;
            this.newlyBehind = newlyBehind;
        }

        public long getFrom() {
            return this.from;
        }

        public long getTo() {
            return this.to;
        }

        public boolean isJump() {
            return this.jump;
        }

        public long getCleanStop() {
            return this.cleanStop;
        }

        public boolean isNewlyBehind() {
            return this.newlyBehind;
        }
    }

    public static final class Store extends WorldSavedData implements Hold {
        public static final String DATA_NAME = "losttales_world_clock";
        static final int DATA_VERSION = 2;
        static final String TAG_VERSION = "DataVersion";
        static final String TAG_LAST_SEEN = "LastSeen";
        static final String TAG_HELD_FROM = "HeldFrom";
        static final String TAG_HELD_TO = "HeldTo";
        static final String TAG_STOPPED_AT = "StoppedAt";

        private long lastSeen;
        private long heldFrom;
        private long heldTo;
        private long stoppedAt;
        private NBTTagCompound preserved;
        private boolean warned;
        private boolean started;
        private boolean behindSaid;

        public Store(String name) {
            super(name);
        }

        @Override
        public synchronized void readFromNBT(NBTTagCompound compound) {
            this.lastSeen = 0L;
            this.heldFrom = 0L;
            this.heldTo = 0L;
            this.stoppedAt = 0L;
            this.preserved = null;
            this.warned = false;
            this.started = false;
            this.behindSaid = false;
            if (compound.getInteger(TAG_VERSION) != DATA_VERSION
                    || !compound.hasKey(TAG_LAST_SEEN, Constants.NBT.TAG_LONG)
                    || !compound.hasKey(TAG_HELD_FROM, Constants.NBT.TAG_LONG)
                    || !compound.hasKey(TAG_HELD_TO, Constants.NBT.TAG_LONG)
                    || !compound.hasKey(TAG_STOPPED_AT, Constants.NBT.TAG_LONG)) {
                this.preserved = (NBTTagCompound)compound.copy();
                return;
            }
            long seen = compound.getLong(TAG_LAST_SEEN);
            long from = compound.getLong(TAG_HELD_FROM);
            long to = compound.getLong(TAG_HELD_TO);
            long stopped = compound.getLong(TAG_STOPPED_AT);
            boolean holding = from != 0L || to != 0L;
            if (seen < 0L || stopped < 0L || holding && (from <= 0L || to <= from)) {
                this.preserved = (NBTTagCompound)compound.copy();
                return;
            }
            this.lastSeen = seen;
            this.heldFrom = from;
            this.heldTo = to;
            this.stoppedAt = stopped;
        }

        @Override
        public synchronized void writeToNBT(NBTTagCompound compound) {
            if (this.preserved != null) {
                NbtTags.copyContents(this.preserved, compound);
                return;
            }
            compound.setInteger(TAG_VERSION, DATA_VERSION);
            compound.setLong(TAG_LAST_SEEN, this.lastSeen);
            compound.setLong(TAG_HELD_FROM, this.heldFrom);
            compound.setLong(TAG_HELD_TO, this.heldTo);
            compound.setLong(TAG_STOPPED_AT, this.stoppedAt);
        }

        public synchronized Look observe(long now) {
            if (this.preserved != null) {
                if (!this.warned) {
                    this.warned = true;
                    LostTalesLog.warning("Could not read the world's clock record. Nothing that"
                            + " would delete data expires until it can be read");
                }
                return Look.NOTHING;
            }
            long cleanStop = 0L;
            if (!this.started) {
                this.started = true;
                cleanStop = this.stoppedAt;
                if (this.stoppedAt != 0L) {
                    this.stoppedAt = 0L;
                    markDirty();
                }
            }
            if (this.lastSeen <= 0L) {
                this.lastSeen = now;
                markDirty();
                return Look.NOTHING;
            }
            long from = this.lastSeen;
            boolean jump = cleanStop == 0L && now - this.lastSeen > JUMP_MILLIS;
            if (jump) {
                this.heldFrom = this.heldTo == 0L ? this.lastSeen
                        : Math.min(this.heldFrom, this.lastSeen);
                this.heldTo = Math.max(this.heldTo, now);
            }
            if (now > this.lastSeen) {
                this.lastSeen = now;
                markDirty();
            }
            boolean behind = isBehind(now);
            boolean newlyBehind = behind && !this.behindSaid;
            this.behindSaid = behind;
            return new Look(from, now, jump, cleanStop, newlyBehind);
        }

        public synchronized Look stop(long now) {
            Look look = observe(now);
            if (this.preserved == null) {
                this.stoppedAt = Math.max(1L, now);
                markDirty();
            }
            return look;
        }

        @Override
        public synchronized boolean holds(long dueAt) {
            return this.preserved != null
                    || this.heldTo != 0L && dueAt > this.heldFrom && dueAt <= this.heldTo;
        }

        public synchronized boolean isHolding() {
            return this.preserved != null || this.heldTo != 0L;
        }

        public synchronized boolean isBehind(long now) {
            return this.preserved == null && this.lastSeen - now > JUMP_MILLIS;
        }

        public synchronized boolean isPreserved() {
            return this.preserved != null;
        }

        public synchronized boolean accept(long now) {
            if (this.preserved != null) {
                return false;
            }
            this.heldFrom = 0L;
            this.heldTo = 0L;
            this.lastSeen = now;
            this.behindSaid = false;
            markDirty();
            return true;
        }

        public synchronized long getLastSeen() {
            return this.lastSeen;
        }

        public synchronized long getHeldFrom() {
            return this.heldFrom;
        }

        public synchronized long getHeldTo() {
            return this.heldTo;
        }

        public synchronized long getStoppedAt() {
            return this.stoppedAt;
        }
    }
}
