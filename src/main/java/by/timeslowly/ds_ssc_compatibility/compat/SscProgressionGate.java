package by.timeslowly.ds_ssc_compatibility.compat;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import net.minecraft.world.entity.player.Player;

/**
 * The single rule for suppressing Shape Shifter Curse progression. Unlike the older food and
 * ability gates, this also covers original_shifter (but not the pre-enable state) so a dragon
 * cannot enter the first non-original form through the suppressed paths.
 */
public final class SscProgressionGate {
    private SscProgressionGate() {
    }

    public static boolean shouldSuppress(Player player) {
        if (player == null || !CompatibilityConfig.SPEC.isLoaded()) {
            return false;
        }

        boolean configured = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        if (!configured) {
            return false;
        }

        return SscProgressionRules.shouldSuppress(
                configured,
                DragonStateProvider.isDragon(player),
                SscFormState.hasEnabledForm(player)
        );
    }
}
