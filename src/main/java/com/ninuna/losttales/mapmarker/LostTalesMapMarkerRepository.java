package com.ninuna.losttales.mapmarker;

import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

// Main thread only.
public final class LostTalesMapMarkerRepository {
    private LostTalesMapMarkerRepository() {}

    public static LostTalesMapMarkerWorldData get(World world) {
        return LostTalesMapMarkerStorage.get(world);
    }

    public static LostTalesMapMarkerRecord createPlayerMarker(
            EntityPlayerMP player, int x, int y, int z, UUID linkToken) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            throw new IllegalArgumentException(
                    "player marker requires a server player");
        }
        UUID markerUuid = UUID.randomUUID();
        String id = "losttales:player/"
                + markerUuid.toString().replace("-", "");
        RoleplayCharacter placer =
                PlayableIdentityResolver.resolve(player).getCharacter();
        LostTalesMapMarkerRecord record =
                LostTalesMapMarkerRecord.createPlayerMarker(
                        id, placer == null ? null : placer.getCharacterId(),
                        player.dimension, x, y, z, linkToken);
        LostTalesMapMarkerWorldData data = get(player.worldObj);
        if (data.getRecord(id) != null) {
            throw new IllegalStateException(
                    "generated duplicate marker id");
        }
        data.saveRecord(record);
        return record;
    }
}
