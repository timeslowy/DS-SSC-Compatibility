package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.DragonFoodSuppression;
import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Dragon Survival changes food properties from a return-value hook on this interface. When Shape
 * Shifter Curse is authoritative for a coexisting player, the whole lookup is wrapped so Dragon
 * Survival's hook sees a suppression marker and returns the value it received, while other mods'
 * hooks still participate in the chain.
 */
@Mixin(value = IItemExtension.class, priority = 1500)
public interface ItemExtensionFoodMixin {
    @WrapMethod(method = "getFoodProperties")
    @Nullable
    private FoodProperties dssc$useShapeShifterCurseAuthority(ItemStack stack, @Nullable LivingEntity entity, Operation<FoodProperties> original) {
        if (entity instanceof Player player && FoodAuthorityGate.blocksDragonSurvivalFood(player)) {
            boolean alreadySuppressed = DragonFoodSuppression.begin();
            try {
                return original.call(stack, entity);
            } finally {
                DragonFoodSuppression.end(alreadySuppressed);
            }
        }

        return original.call(stack, entity);
    }
}
