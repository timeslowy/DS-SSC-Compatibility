package by.timeslowly.ds_ssc_compatibility.event;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.compat.SscAbilityAuthority;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Re-evaluates SSC capability suspension before the player and its Apoli powers tick. */
@EventBusSubscriber(modid = DS_SSC_Compatibility.MODID)
public final class SscAbilityAuthorityEvents {
    private SscAbilityAuthorityEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(final PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SscAbilityAuthority.reconcile(player);
        }
    }
}
