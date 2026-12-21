package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionGate;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;

/**
 * Freezes the instinct snapshot for suppressed players. The original serverTick loop still runs
 * so SSC updates its rate cache and syncs the displayed rate, while the rate is forced to zero and
 * sustained-effect durations are not advanced.
 */
@Mixin(targets = "net.onixary.shapeShifterCurseFabric.player_form.utils.InstinctUtils")
public abstract class InstinctUtilsMixin {
    @Inject(method = "getBaseInstinctRate", at = @At("HEAD"), cancellable = true)
    private static void dssc$freezeBaseInstinctRate(Player player, CallbackInfoReturnable<Float> callback) {
        if (SscProgressionGate.shouldSuppress(player)) {
            callback.setReturnValue(0.0F);
        }
    }

    @WrapOperation(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/onixary/shapeShifterCurseFabric/player_form/utils/InstinctUtils;calcRate(Ljava/util/HashMap;Z)F"
            )
    )
    private static float dssc$freezeSustainedInstinctRate(
            HashMap<?, ?> effects,
            boolean checkExist,
            Operation<Float> original,
            @Local ServerPlayer player
    ) {
        if (SscProgressionGate.shouldSuppress(player)) {
            // Do not invoke calcRate: it also decrements each sustained effect's remaining duration.
            return 0.0F;
        }
        return original.call(effects, checkExist);
    }

    @Inject(method = "checkThreshold", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipInstinctThreshold(
            ServerPlayer player,
            float instinctValue,
            CallbackInfo callback
    ) {
        if (SscProgressionGate.shouldSuppress(player)) {
            callback.cancel();
        }
    }

    @Inject(
            method = "addInstinctEffect(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/resources/ResourceLocation;FIZ)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void dssc$skipAddedInstinctEffect(
            Player player,
            ResourceLocation effectId,
            float value,
            int duration,
            boolean immediate,
            CallbackInfo callback
    ) {
        if (SscProgressionGate.shouldSuppress(player)) {
            callback.cancel();
        }
    }
}
