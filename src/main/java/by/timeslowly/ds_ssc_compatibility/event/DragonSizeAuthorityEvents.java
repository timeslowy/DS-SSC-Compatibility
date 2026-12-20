package by.timeslowly.ds_ssc_compatibility.event;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.compat.DragonSizeAuthority;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Re-evaluates the server-authoritative size state after all powers and forms have ticked. */
@EventBusSubscriber(modid = DS_SSC_Compatibility.MODID)
public final class DragonSizeAuthorityEvents {
    private DragonSizeAuthorityEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(final PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DragonSizeAuthority.reconcile(player);
        }
    }
}
