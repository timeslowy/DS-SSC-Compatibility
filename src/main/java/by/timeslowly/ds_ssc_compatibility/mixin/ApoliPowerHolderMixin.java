package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.SscAbilitySuspension;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The single Apoli read/tick boundary. Suspended SSC powers stay in the raw maps and keep being
 * saved, but all gameplay-facing reads, Apoli's server tick, active-power lookup and HUD queries
 * no longer return them. Grant/revoke bookkeeping keeps using the raw maps directly. A new grant
 * while suspended runs Apoli's normal callbacks first, then the compatibility controller immediately
 * quiesces any state those callbacks materialized.
 */
@Mixin(targets = "io.github.apace100.apoli.component.PowerHolderComponentImpl", remap = false)
public abstract class ApoliPowerHolderMixin {
    @Shadow
    @Final
    private LivingEntity owner;

    @Inject(method = "getPowers()Ljava/util/List;", at = @At("RETURN"))
    private void dssc$filterAllPowers(CallbackInfoReturnable<List<Object>> callback) {
        ApoliPowerHolderAccessor raw = (ApoliPowerHolderAccessor) (Object) this;
        callback.getReturnValue().removeIf(power -> SscAbilitySuspension.isEffectSuppressed(owner, power, raw));
    }

    @Inject(method = "getPowers(Ljava/lang/Class;Z)Ljava/util/List;", at = @At("RETURN"))
    private void dssc$filterTypedPowers(Class<?> powerClass, boolean includeInactive,
                                         CallbackInfoReturnable<List<Object>> callback) {
        ApoliPowerHolderAccessor raw = (ApoliPowerHolderAccessor) (Object) this;
        callback.getReturnValue().removeIf(power -> SscAbilitySuspension.isEffectSuppressed(owner, power, raw));
    }

    @Inject(method = "getPower", at = @At("RETURN"), cancellable = true)
    private void dssc$hideSinglePower(CallbackInfoReturnable<Object> callback) {
        ApoliPowerHolderAccessor raw = (ApoliPowerHolderAccessor) (Object) this;
        Object power = callback.getReturnValue();
        if (!SscAbilitySuspension.isInternalLifecycleLookup()
                && power != null && SscAbilitySuspension.isEffectSuppressed(owner, power, raw)) {
            callback.setReturnValue(null);
        }
    }

    /**
     * Keep the single-argument presence check consistent with getPower(). Apoli's
     * PowerType.isActive(entity) does `if (component.hasPower(this)) getPower(this).isActive()`;
     * returning true here while getPower() is filtered would therefore crash every such lookup.
     * The two-argument hasPower(type, source) stays raw because grant/revoke bookkeeping needs it.
     */
    @Redirect(
            method = "hasPower(Lio/github/apace100/apoli/power/PowerType;)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentHashMap;containsKey(Ljava/lang/Object;)Z")
    )
    private boolean dssc$hasPowerIgnoresSuspended(ConcurrentHashMap<Object, Object> powers, Object powerType) {
        boolean present = powers.containsKey(powerType);
        Object power = powers.get(powerType);
        ApoliPowerHolderAccessor raw = (ApoliPowerHolderAccessor) (Object) this;
        return present && !(power != null && SscAbilitySuspension.isEffectSuppressed(owner, power, raw));
    }

    @Inject(method = "getPowerTypes(Z)Ljava/util/Set;", at = @At("RETURN"))
    private void dssc$filterPowerTypes(boolean includeSubPowers, CallbackInfoReturnable<Set<Object>> callback) {
        ApoliPowerHolderAccessor raw = (ApoliPowerHolderAccessor) (Object) this;
        callback.getReturnValue().removeIf(type -> {
            Object power = raw.dssc$getRawPowers().get(type);
            return power != null && SscAbilitySuspension.isEffectSuppressed(owner, power, raw);
        });
    }

    @Inject(
            method = "addPower(Lio/github/apace100/apoli/power/PowerType;Lnet/minecraft/resources/ResourceLocation;)Z",
            at = @At("RETURN")
    )
    private void dssc$quiesceFallbackAfterAdd(CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) {
            SscAbilitySuspension.afterPowerAdded(owner);
        }
    }
}
