package by.timeslowly.ds_ssc_compatibility.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CompatibilityConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<FoodAuthority> FOOD_AUTHORITY;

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

        SPEC = builder.build();
    }

    private CompatibilityConfig() {
    }
}
