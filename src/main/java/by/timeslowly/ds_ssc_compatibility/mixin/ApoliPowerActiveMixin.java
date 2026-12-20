package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.SscAbilitySuspension;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Defence in depth for callers that already hold a Power reference. Holder queries and the server
 * tick are filtered as well; this also makes Apoli conditions see a suspended power as inactive.
 */
@Mixin(targets = "io.github.apace100.apoli.power.Power", remap = false)
public abstract class ApoliPowerActiveMixin {
    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void dssc$inactiveWhileSscSuspended(CallbackInfoReturnable<Boolean> callback) {
        LivingEntity owner = ((ApoliPowerAccessor) this).dssc$getEntity();
        if (SscAbilitySuspension.isEffectSuppressed(owner, this)) {
            callback.setReturnValue(false);
        }
    }
}
