package by.timeslowly.ds_ssc_compatibility.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CompatibilityConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<FoodAuthority> FOOD_AUTHORITY;
    public static final ModConfigSpec.BooleanValue ALLOW_CONCURRENT_ABILITIES;
    public static final ModConfigSpec.BooleanValue SUPPRESS_SSC_PROGRESSION;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        FOOD_AUTHORITY = builder
                .comment(
                        "Which food rules apply to a player who is both a Dragon Survival dragon and a Shape Shifter Curse non-original form.",
                        "UNCHANGED preserves the old behavior: both mods keep handling food.",
                        "DRAGON_SURVIVAL suppresses Shape Shifter Curse/Apoli modify_food and custom_edible food for that player.",
                        "SHAPE_SHIFTER_CURSE suppresses Dragon Survival's food-property and eating-duration changes for that player.",
                        "When the chosen mod is disabled by its own settings, or has no special rule for an item, vanilla behavior applies; the other mod does not take over.",
                        "This is a server-side setting; clients receive the value from the server."
                )
                .defineEnum("foodAuthority", FoodAuthority.UNCHANGED);

        ALLOW_CONCURRENT_ABILITIES = builder
                .comment(
                        "Whether Shape Shifter Curse skills and passives may stay effective alongside a Dragon Survival dragon.",
                        "true keeps both sides active. false suspends only Shape Shifter Curse powers for a player who is simultaneously a Dragon Survival dragon and in a Shape Shifter Curse non-original form; Dragon Survival stays untouched.",
                        "The switch is scoped to Apoli powers granted by Shape Shifter Curse forms, extra powers and perks. It does not disable the form itself, its model or size, food rules, core mana registration, or accessory powers granted under an item id.",
                        "Food eating rules remain controlled by foodAuthority.",
                        "Note: when false, Shape Shifter Curse powers that trigger instinct changes from item use are suspended too (for example the catalyst/golden-apple ActionOnItemUsePower). Eating a catalyst then does not increase instinct even when suppressSscProgression is false.",
                        "This is a server-side setting; clients receive the authoritative per-player state from the server."
                )
                .define("allowConcurrentAbilities", true);

        SUPPRESS_SSC_PROGRESSION = builder
                .comment(
                        "When enabled, a player who is a Dragon Survival dragon and has an enabled Shape Shifter Curse form (including the post-enable original form) cannot progress or regress through Shape Shifter Curse instincts, the cursed moon, catalysts or inhibitors.",
                        "While active, the current instinct value and remaining sustained-effect durations are frozen, the displayed instinct rate is zero, new instinct effects are ignored, and the four Shape Shifter Curse catalyst/inhibitor items are refused with a message.",
                        "This also blocks entering the first non-original Shape Shifter Curse form while the player is a dragon.",
                        "Already-running transformations finish normally. Enabling while a cursed-moon transform is already recorded clears the pending moon reversal without changing the current form.",
                        "This option is independent of allowConcurrentAbilities. If allowConcurrentAbilities is false, Shape Shifter Curse item-use powers that trigger instinct changes (such as the catalyst/golden-apple ActionOnItemUsePower) are already suspended; eating a catalyst cannot increase instinct even with this option disabled.",
                        "Default false preserves the old behavior. This is a server-side setting."
                )
                .define("suppressSscProgression", false);

        SPEC = builder.build();
    }

    private CompatibilityConfig() {
    }
}
