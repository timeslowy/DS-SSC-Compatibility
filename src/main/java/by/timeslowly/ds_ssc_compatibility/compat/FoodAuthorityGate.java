package by.timeslowly.ds_ssc_compatibility.compat;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import by.timeslowly.ds_ssc_compatibility.config.FoodAuthority;
import net.minecraft.world.entity.player.Player;

/** The single place that decides whether either food system has to be suppressed. */
public final class FoodAuthorityGate {
    private FoodAuthorityGate() {
    }

    public static FoodAuthority currentAuthority(Player player) {
        if (player == null || !CompatibilityConfig.SPEC.isLoaded()) {
            return FoodAuthority.UNCHANGED;
        }

        FoodAuthority configured = CompatibilityConfig.FOOD_AUTHORITY.get();
        if (configured == FoodAuthority.UNCHANGED) {
            return FoodAuthority.UNCHANGED;
        }

        boolean isDragon = DragonStateProvider.isDragon(player);
        if (!isDragon) {
            return FoodAuthority.UNCHANGED;
        }

        boolean isNonOriginalSscForm = SscFormState.isNonOriginalForm(player);
        return FoodAuthorityRules.resolve(configured, true, isNonOriginalSscForm);
    }

    public static boolean blocksShapeShifterCurseFood(Player player) {
        return currentAuthority(player) == FoodAuthority.DRAGON_SURVIVAL;
    }

    public static boolean blocksDragonSurvivalFood(Player player) {
        return currentAuthority(player) == FoodAuthority.SHAPE_SHIFTER_CURSE;
    }
}
