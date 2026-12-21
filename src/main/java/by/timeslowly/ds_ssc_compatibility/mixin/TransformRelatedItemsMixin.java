package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionGate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Defence in depth for the four effective Shape Shifter Curse catalyst/inhibitor item handlers. */
@Mixin(targets = "net.onixary.shapeShifterCurseFabric.player_form.utils.TransformRelatedItems")
public abstract class TransformRelatedItemsMixin {
    @Inject(method = "OnUseCatalyst", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipCatalyst(Player player, ItemStack stack, CallbackInfo callback) {
        dssc$skipIfSuppressed(player, callback);
    }

    @Inject(method = "OnUsePowerfulCatalyst", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipPowerfulCatalyst(Player player, ItemStack stack, CallbackInfo callback) {
        dssc$skipIfSuppressed(player, callback);
    }

    @Inject(method = "OnUseCure", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipInhibitor(Player player, ItemStack stack, CallbackInfo callback) {
        dssc$skipIfSuppressed(player, callback);
    }

    @Inject(method = "OnUseCreativeCure", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipCreativeInhibitor(Player player, ItemStack stack, CallbackInfo callback) {
        dssc$skipIfSuppressed(player, callback);
    }

    private static void dssc$skipIfSuppressed(Player player, CallbackInfo callback) {
        if (SscProgressionGate.shouldSuppress(player)) {
            callback.cancel();
        }
    }
}
