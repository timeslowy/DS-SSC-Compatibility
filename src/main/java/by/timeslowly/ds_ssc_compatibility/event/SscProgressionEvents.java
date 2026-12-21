package by.timeslowly.ds_ssc_compatibility.event;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionState;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Drops stale cursed-moon reversal markers before Shape Shifter Curse's end-of-server-tick logic. */
@EventBusSubscriber(modid = DS_SSC_Compatibility.MODID)
public final class SscProgressionEvents {
    private SscProgressionEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(final PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SscProgressionState.clearPendingCursedMoonState(player);
        }
    }
}
