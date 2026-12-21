package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionGate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stops both the cursed-moon progression and its automatic end-of-moon reversal for suppressed players. */
@Mixin(targets = "net.onixary.shapeShifterCurseFabric.cursed_moon.CursedMoon")
public abstract class CursedMoonMixin {
    @Inject(method = "applyStartCursedMoonEffect", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipCursedMoonStart(Level level, Player player, CallbackInfo callback) {
        if (SscProgressionGate.shouldSuppress(player)) {
            callback.cancel();
        }
    }

    @Inject(method = "applyEndCursedMoonEffect", at = @At("HEAD"), cancellable = true)
    private static void dssc$skipCursedMoonEnd(Level level, Player player, CallbackInfo callback) {
        if (SscProgressionGate.shouldSuppress(player)) {
            callback.cancel();
        }
    }
}
