package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionGate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Refuses the four effective SSC catalyst/inhibitor items before they can be used or eaten. */
@Mixin(targets = {
        "net.onixary.shapeShifterCurseFabric.items.Catalyst",
        "net.onixary.shapeShifterCurseFabric.items.PowerfulCatalyst",
        "net.onixary.shapeShifterCurseFabric.items.Inhibitor",
        "net.onixary.shapeShifterCurseFabric.items.CreativeInhibitor"
})
public abstract class SscTransformItemMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void dssc$refuseUse(
            Level level,
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> callback
    ) {
        if (SscProgressionGate.shouldSuppress(player)) {
            dssc$showSuppressed(player);
            callback.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
            callback.cancel();
        }
    }

    @Inject(method = "finishUsingItem", at = @At("HEAD"), cancellable = true)
    private void dssc$refuseFinishUsingItem(
            ItemStack stack,
            Level level,
            LivingEntity user,
            CallbackInfoReturnable<ItemStack> callback
    ) {
        if (user instanceof Player player && SscProgressionGate.shouldSuppress(player)) {
            dssc$showSuppressed(player);
            callback.setReturnValue(stack);
            callback.cancel();
        }
    }

    private static void dssc$showSuppressed(Player player) {
        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("message.ds_ssc_compatibility.suppressed"), true);
        }
    }
}
