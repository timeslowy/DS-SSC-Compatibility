package by.timeslowly.ds_ssc_compatibility.compat;

/** Marks the current food-property lookup as owned by Shape Shifter Curse, not Dragon Survival. */
public final class DragonFoodSuppression {
    private static final ThreadLocal<Boolean> SUPPRESSED = new ThreadLocal<>();

    private DragonFoodSuppression() {
    }

    public static boolean begin() {
        boolean alreadySuppressed = Boolean.TRUE.equals(SUPPRESSED.get());
        if (!alreadySuppressed) {
            SUPPRESSED.set(Boolean.TRUE);
        }
        return alreadySuppressed;
    }

    public static void end(boolean alreadySuppressed) {
        if (alreadySuppressed) {
            SUPPRESSED.set(Boolean.TRUE);
        } else {
            SUPPRESSED.remove();
        }
    }

    public static boolean isSuppressing() {
        return Boolean.TRUE.equals(SUPPRESSED.get());
    }
}
