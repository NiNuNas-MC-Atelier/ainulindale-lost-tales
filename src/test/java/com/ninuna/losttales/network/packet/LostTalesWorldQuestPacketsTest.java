package com.ninuna.losttales.network.packet;

import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.world.WorldQuestFixtures;
import com.ninuna.losttales.quest.world.WorldQuestNbtCodec;
import com.ninuna.losttales.quest.world.WorldQuestRules;
import com.ninuna.losttales.quest.world.WorldQuestRun;
import com.ninuna.losttales.quest.world.WorldQuestView;
import com.ninuna.losttales.quest.world.WorldQuestWorldData;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LostTalesWorldQuestPacketsTest {
    private final UUID aldric = UUID.fromString(
            "00000000-0000-0000-0000-00000000a1d1");

    @Test
    public void aServerQuestKeepsItsWorldAndConversationBlocks() {
        LostTalesQuestDefinition quest = WorldQuestFixtures.greenway();
        List<LostTalesServerQuestSyncPacket> packets =
                LostTalesServerQuestSyncPacket.packetsFor(
                        Collections.singletonList(quest), false);
        assertEquals(1, packets.size());
        ByteBuf buffer = Unpooled.buffer();
        packets.get(0).toBytes(buffer);
        LostTalesServerQuestSyncPacket decoded =
                new LostTalesServerQuestSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertFalse(decoded.replaces());
        LostTalesQuestDefinition read = decoded.getQuests().get(0);
        assertTrue(read.isWorldQuest());
        assertEquals("7", read.getWorld().get("days"));
        assertEquals(2, read.getStages().get(0).getObjectives().size());
    }

    @Test
    public void anEmptyListStillClearsTheClients() {
        List<LostTalesServerQuestSyncPacket> packets =
                LostTalesServerQuestSyncPacket.packetsFor(
                        Collections.<LostTalesQuestDefinition>emptyList(), true);
        assertEquals(1, packets.size());
        assertTrue(packets.get(0).replaces());
        assertTrue(packets.get(0).getQuests().isEmpty());
        assertTrue(LostTalesServerQuestSyncPacket.packetsFor(
                Collections.<LostTalesQuestDefinition>emptyList(), false)
                .isEmpty());
    }

    @Test
    public void eachPlayerIsSentTheirOwnPart() {
        WorldQuestWorldData data = new WorldQuestWorldData(WorldQuestWorldData.DATA_NAME);
        data.start("losttales:world/greenway", 0L, 1000L);
        data.add("losttales:world/greenway", "orcs", 4, 500, this.aldric);
        data.add("losttales:world/greenway", "orcs", 6, 500,
                UUID.randomUUID());
        LostTalesWorldQuestSyncPacket packet = LostTalesWorldQuestSyncPacket
                .of(data.runs(), this.aldric);
        ByteBuf buffer = Unpooled.buffer();
        packet.toBytes(buffer);
        LostTalesWorldQuestSyncPacket decoded =
                new LostTalesWorldQuestSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        WorldQuestView view = decoded.getViews().get(0);
        assertEquals(WorldQuestRun.State.RUNNING, view.getState());
        assertEquals(10, view.getCount("orcs"));
        assertEquals(2, view.getHelpers());
        assertEquals(4, view.getMine());
        assertEquals(1000L, view.getEndsAt());
    }

    @Test
    public void thePodiumTravelsWithTheRun() {
        WorldQuestWorldData data = new WorldQuestWorldData(WorldQuestWorldData.DATA_NAME);
        data.start("losttales:world/greenway", 0L, 1000L);
        data.add("losttales:world/greenway", "orcs", 4, 500, this.aldric);
        java.util.Map<String, WorldQuestView> podiums =
                new java.util.HashMap<String, WorldQuestView>();
        podiums.put("losttales:world/greenway", WorldQuestView.of(
                data.run("losttales:world/greenway"), null,
                java.util.Arrays.asList("Aldric", "Tobin"),
                java.util.Arrays.asList(Integer.valueOf(40), Integer.valueOf(22))));
        ByteBuf buffer = Unpooled.buffer();
        LostTalesWorldQuestSyncPacket.of(data.runs(), this.aldric, podiums)
                .toBytes(buffer);
        LostTalesWorldQuestSyncPacket decoded = new LostTalesWorldQuestSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        WorldQuestView view = decoded.getViews().get(0);
        assertEquals(java.util.Arrays.asList("Aldric", "Tobin"), view.getPodiumNames());
        assertEquals(Integer.valueOf(22), view.getPodiumParts().get(1));
        assertEquals("the player's own part stays theirs", 4, view.getMine());
    }

    @Test
    public void everyRunTheWorldKeepsFitsOnePacket() {
        WorldQuestWorldData data = new WorldQuestWorldData(
                WorldQuestWorldData.DATA_NAME);
        for (int run = 0; run < WorldQuestNbtCodec.MAX_RUNS; run++) {
            String questId = longest("q" + run);
            data.start(questId, 0L, 1000L);
            for (int count = 0; count < WorldQuestNbtCodec.MAX_COUNTS;
                 count++) {
                data.add(questId, longest("o" + count), 1, 5, this.aldric);
            }
        }
        ByteBuf buffer = Unpooled.buffer();
        LostTalesWorldQuestSyncPacket.of(data.runs(), this.aldric)
                .toBytes(buffer);
        LostTalesWorldQuestSyncPacket decoded =
                new LostTalesWorldQuestSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(WorldQuestNbtCodec.MAX_RUNS, decoded.getViews().size());
    }

    @Test
    public void aRunThatCannotBeSentIsLeftOut() {
        WorldQuestWorldData data = new WorldQuestWorldData(
                WorldQuestWorldData.DATA_NAME);
        data.start(longest("q") + "x", 0L, 1000L);
        data.start("losttales:world/greenway", 0L, 1000L);
        ByteBuf buffer = Unpooled.buffer();
        LostTalesWorldQuestSyncPacket.of(data.runs(), this.aldric)
                .toBytes(buffer);
        LostTalesWorldQuestSyncPacket decoded =
                new LostTalesWorldQuestSyncPacket();
        decoded.fromBytes(buffer);
        assertFalse(decoded.isMalformed());
        assertEquals(1, decoded.getViews().size());
    }

    private static String longest(String prefix) {
        StringBuilder id = new StringBuilder(prefix);
        while (id.length() < WorldQuestRules.MAX_ID_BYTES) {
            id.append('x');
        }
        return id.toString();
    }

    @Test
    public void aPayloadOfAnyOtherShapeIsRefused() {
        ByteBuf unknownState = Unpooled.buffer();
        unknownState.writeInt(1);
        LostTalesPacketCodec.writeUtf8String(unknownState, "x", 256);
        unknownState.writeByte(9);
        unknownState.writeLong(0L);
        unknownState.writeLong(0L);
        unknownState.writeInt(0);
        unknownState.writeInt(0);
        unknownState.writeInt(0);
        LostTalesWorldQuestSyncPacket decoded =
                new LostTalesWorldQuestSyncPacket();
        decoded.fromBytes(unknownState);
        assertTrue(decoded.isMalformed());
        assertTrue(decoded.getViews().isEmpty());

        ByteBuf trailing = Unpooled.buffer();
        LostTalesWorldQuestSyncPacket.of(
                Collections.<WorldQuestRun>emptyList(), this.aldric)
                .toBytes(trailing);
        trailing.writeByte(1);
        LostTalesWorldQuestSyncPacket extra =
                new LostTalesWorldQuestSyncPacket();
        extra.fromBytes(trailing);
        assertTrue(extra.isMalformed());
    }
}
