package by.timeslowly.ds_ssc_compatibility.config;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

import java.util.Locale;

/**
 * Which food rules apply to a player who is simultaneously a Dragon Survival dragon and a
 * non-original Shape Shifter Curse form.
 */
public enum FoodAuthority implements TranslatableEnum {
    /** Keep the historical behavior: let both mods handle food as before. */
    UNCHANGED,
    /** Only Dragon Survival's food rules apply to the coexisting player. */
    DRAGON_SURVIVAL,
    /** Only Shape Shifter Curse's (including its embedded Apoli) food rules apply. */
    SHAPE_SHIFTER_CURSE;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("ds_ssc_compatibility.configuration.foodAuthority." + name().toLowerCase(Locale.ROOT));
    }
}
