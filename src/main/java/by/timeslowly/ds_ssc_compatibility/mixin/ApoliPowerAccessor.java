package by.timeslowly.ds_ssc_compatibility.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accesses Apoli's owner field; @Shadow cannot refer to a field declared by a superclass. */
@Mixin(targets = "io.github.apace100.apoli.power.Power")
public interface ApoliPowerAccessor {
    @Accessor("entity")
    LivingEntity dssc$getEntity();
}
