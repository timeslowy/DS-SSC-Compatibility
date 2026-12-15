package by.timeslowly.ds_ssc_compatibility.mixin;

import by.dragonsurvivalteam.dragonsurvival.client.gui.hud.FoodBar;
import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dragon Survival replaces the vanilla food layer with its species-styled bar. When Shape Shifter
 * Curse owns the food rules, leaving that replacement in place would draw it in addition to
 * AppleSkin's restored (vanilla-style) overlays. Returning false makes Dragon Survival's HUD
 * handler keep the original vanilla food layer, so only one base food bar is visible.
 */
@Mixin(value = FoodBar.class, priority = 2000)
public abstract class DragonSurvivalFoodBarMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void dssc$useVanillaFoodBarForShapeShifterCurse(
            GuiGraphics graphics,
            int width,
            int height,
            CallbackInfoReturnable<Boolean> callback
    ) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && FoodAuthorityGate.blocksDragonSurvivalFood(player)) {
            callback.setReturnValue(false);
        }
    }
}
