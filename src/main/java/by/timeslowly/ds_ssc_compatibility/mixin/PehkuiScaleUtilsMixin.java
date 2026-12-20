package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.DragonSizeAuthority;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import virtuoel.pehkui.api.ScaleType;
import virtuoel.pehkui.util.ScaleUtils;

/**
 * The single consumption boundary for Pehkui's effective scale on a player. Returning identity
 * here leaves Pehkui's stored and synchronized scale data untouched, so Shape Shifter Curse
 * resumes its original size as soon as the player leaves the coexisting state.
 */
@Mixin(value = ScaleUtils.class, remap = false)
public abstract class PehkuiScaleUtilsMixin {
    @Inject(
            method = "getTypedScale(Lnet/minecraft/world/entity/Entity;Lvirtuoel/pehkui/api/ScaleType;F)F",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void dssc$neutralizeScaleForDragonSizedPlayer(
            final Entity entity,
            final ScaleType scaleType,
            final float tickDelta,
            final CallbackInfoReturnable<Float> callback
    ) {
        if (scaleType != null && DragonSizeAuthority.isActive(entity)) {
            callback.setReturnValue(DragonSizeAuthority.NEUTRAL_SCALE);
        }
    }
}
