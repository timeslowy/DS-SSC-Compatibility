package by.timeslowly.ds_ssc_compatibility.mixin;

import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AppleSkin is a client-only optional integration of Dragon Survival. Under Shape Shifter Curse
 * authority the DS-restyled hunger and saturation overlays must not be used. The hunger redirect
 * already falls back to AppleSkin's original rendering when the sprite lookup returns null. The
 * saturation handler also remaps UV coordinates unconditionally, so that handler is cancelled to
 * leave AppleSkin's original arguments untouched.
 * <p>
 * The targeted methods are added to AppleSkin's HUD handler by Dragon Survival's own mixin.
 * Higher priority numbers are applied later in Sponge Mixin, so 2000 runs after DS's default 1000.
 * Sponge Mixin aliases the ModifyArgs callback to the args$cnd000$dragonsurvival$... name below.
 * That injector is optional (require = 0), so a different Dragon Survival build cannot crash startup
 * if it renames this private callback.
 */
@Pseudo
@Mixin(targets = "squeek.appleskin.client.HUDOverlayHandler", priority = 2000)
public abstract class AppleSkinDragonOverlayMixin {
    @Inject(method = "dragonSurvival$getDragonFoodSprites", at = @At("HEAD"), cancellable = true)
    private static void dssc$hideDragonAppleSkinFoodSprites(CallbackInfoReturnable<ResourceLocation> callback) {
        if (usesShapeShifterCursePresentation()) {
            callback.setReturnValue(null);
        }
    }

    @Inject(
            method = "args$cnd000$dragonsurvival$dragonSurvival$changeSaturationIcons",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void dssc$keepAppleSkinSaturationRendering(CallbackInfo callback) {
        if (usesShapeShifterCursePresentation()) {
            callback.cancel();
        }
    }

    private static boolean usesShapeShifterCursePresentation() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && FoodAuthorityGate.blocksDragonSurvivalFood(player);
    }
}
