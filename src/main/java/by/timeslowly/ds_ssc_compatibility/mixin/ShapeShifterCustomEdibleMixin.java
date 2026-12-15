package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * custom_edible bypasses Apoli's ModifyFoodPower and even makes non-food items edible. Its cached
 * per-player map is read through this single method by item use, eating, animations and tooltips,
 * so suppressing the lookup covers all of those paths (including a stale cache after a form change).
 */
@Mixin(targets = "net.onixary.shapeShifterCurseFabric.util.CustomEdibleUtils")
public abstract class ShapeShifterCustomEdibleMixin {
    @Inject(method = "getPowerFoodComponent", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipCustomEdibleForDragonSurvival(
            Player player,
            ItemStack stack,
            CallbackInfoReturnable<FoodProperties> callback
    ) {
        if (FoodAuthorityGate.blocksShapeShifterCurseFood(player)) {
            callback.setReturnValue(null);
        }
    }
}
