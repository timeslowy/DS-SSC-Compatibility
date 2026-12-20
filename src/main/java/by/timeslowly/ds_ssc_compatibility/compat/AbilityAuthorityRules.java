package by.timeslowly.ds_ssc_compatibility.compat;

/** Pure decision logic for suspending Shape Shifter Curse abilities on a coexisting player. */
public final class AbilityAuthorityRules {
    private AbilityAuthorityRules() {
    }

    public static boolean shouldSuspend(boolean allowConcurrentAbilities, boolean isDragon,
                                        boolean isNonOriginalShapeShifterCurseForm) {
        return !allowConcurrentAbilities && isDragon && isNonOriginalShapeShifterCurseForm;
    }
}
