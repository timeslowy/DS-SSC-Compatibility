package by.timeslowly.ds_ssc_compatibility.compat;

/** Pure decision logic for freezing Shape Shifter Curse progression while a dragon form is present. */
public final class SscProgressionRules {
    private SscProgressionRules() {
    }

    public static boolean shouldSuppress(boolean configured, boolean isDragon, boolean hasEnabledShapeShifterCurseForm) {
        return configured && isDragon && hasEnabledShapeShifterCurseForm;
    }
}
