package com.ninuna.losttales.client.fellowship;

import com.ninuna.losttales.fellowship.model.FellowshipIcon;
import com.ninuna.losttales.fellowship.sync.FellowshipSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipStateSnapshot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientFellowshipIcons {
    private static final Map<FellowshipIcon, ItemStack> STACKS =
            new HashMap<FellowshipIcon, ItemStack>();

    private ClientFellowshipIcons() {}

    public static synchronized ItemStack stackOf(FellowshipIcon icon) {
        if (icon == null) {
            return null;
        }
        if (!STACKS.containsKey(icon)) {
            Object item = Item.itemRegistry.getObject(icon.getItemName());
            STACKS.put(icon, item instanceof Item
                    ? new ItemStack((Item)item, 1, icon.getDamage()) : null);
        }
        return STACKS.get(icon);
    }

    public static ItemStack stackOf(UUID fellowshipId) {
        FellowshipStateSnapshot state = ClientFellowshipStateCache.getSnapshot();
        FellowshipSnapshot fellowship = state == null ? null : state.getFellowship(fellowshipId);
        return fellowship == null ? null : stackOf(fellowship.getIcon());
    }

    public static synchronized void clear() {
        STACKS.clear();
    }
}
