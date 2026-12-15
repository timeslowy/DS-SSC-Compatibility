package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Apoli checks doesApply for every food power in the eat path (including the always-edible check).
 * Turning it false for one player removes nutrition/saturation modifiers, food effects and actions
 * supplied by modify_food without changing any power data.
 */
@Mixin(targets = "io.github.apace100.apoli.power.ModifyFoodPower")
public abstract class ApoliModifyFoodPowerMixin {
    @Inject(method = "doesApply", at = @At("HEAD"), cancellable = true)
    private void dssc$skipModifyFoodForDragonSurvival(ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        if (((ApoliPowerAccessor) (Object) this).dssc$getEntity() instanceof Player player
                && FoodAuthorityGate.blocksShapeShifterCurseFood(player)) {
            callback.setReturnValue(false);
        }
    }
}
