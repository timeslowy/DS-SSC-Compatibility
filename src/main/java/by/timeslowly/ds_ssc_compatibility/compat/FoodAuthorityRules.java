package by.timeslowly.ds_ssc_compatibility.compat;

import by.timeslowly.ds_ssc_compatibility.config.FoodAuthority;

/** Pure decision logic, kept independent of Minecraft so it can be unit-tested. */
public final class FoodAuthorityRules {
    private FoodAuthorityRules() {
    }

    public static FoodAuthority resolve(FoodAuthority configured, boolean isDragon, boolean isNonOriginalSscForm) {
        if (configured == null || configured == FoodAuthority.UNCHANGED) {
            return FoodAuthority.UNCHANGED;
        }
        if (!isDragon || !isNonOriginalSscForm) {
            return FoodAuthority.UNCHANGED;
        }
        return configured;
    }
}
