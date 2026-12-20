package by.timeslowly.ds_ssc_compatibility.client;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.compat.DragonSizeAuthority;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Applies the synchronized authority state to the client's cached entity dimensions. The local
 * player's refreshed dimensions are also what its movement prediction uses; remote players get
 * the same refresh so their culling, shadows and rendering use the dragon-sized bounds.
 */
@EventBusSubscriber(modid = DS_SSC_Compatibility.MODID, value = Dist.CLIENT)
public final class DragonSizeAuthorityClientEvents {
    private static final Map<AbstractClientPlayer, Boolean> APPLIED = new WeakHashMap<>();

    private DragonSizeAuthorityClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(final ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            APPLIED.clear();
            return;
        }

        for (AbstractClientPlayer player : level.players()) {
            boolean active = DragonSizeAuthority.isActive(player);
            Boolean previous = APPLIED.put(player, active);
            if (previous != null && previous != active) {
                // The synchronized switch belongs to the server's dimension refresh. Rebuild this
                // side's cached dimensions with the new Pehkui policy before the next prediction.
                player.refreshDimensions();
            } else if (previous == null && active) {
                // A player may already be a coexisting dragon when first seen (login or tracking).
                player.refreshDimensions();
            }
        }
    }
}
