package by.timeslowly.ds_ssc_compatibility.mixin;

import by.dragonsurvivalteam.dragonsurvival.common.handlers.DragonFoodHandler;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.timeslowly.ds_ssc_compatibility.compat.DragonFoodSuppression;
import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DragonFoodHandler.class)
public abstract class DragonFoodHandlerMixin {
    @Inject(method = "getDragonFoodProperties", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipDragonFoodForShapeShifterCurse(
            Holder<DragonSpecies> species,
            ItemStack stack,
            @Nullable FoodProperties original,
            CallbackInfoReturnable<FoodProperties> callback
    ) {
        if (DragonFoodSuppression.isSuppressing()) {
            callback.setReturnValue(original);
        }
    }

    @Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipDragonFoodDurationForShapeShifterCurse(
            ItemStack stack,
            Player player,
            int original,
            CallbackInfoReturnable<Integer> callback
    ) {
        if (FoodAuthorityGate.blocksDragonSurvivalFood(player)) {
            callback.setReturnValue(original);
        }
    }
}
