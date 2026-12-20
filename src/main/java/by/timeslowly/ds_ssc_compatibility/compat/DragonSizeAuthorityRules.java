package by.timeslowly.ds_ssc_compatibility.compat;

/** Pure decision logic for whether Dragon Survival owns a player's effective size. */
public final class DragonSizeAuthorityRules {
    private DragonSizeAuthorityRules() {
    }

    /**
     * Size arbitration only applies while the player has both forms. When either form is absent
     * the mods keep their original behavior, including Shape Shifter Curse's use of Pehkui.
     */
    public static boolean shouldArbitrate(boolean isDragon, boolean hasShapeShifterCurseForm) {
        return isDragon && hasShapeShifterCurseForm;
    }
}
