package by.timeslowly.ds_ssc_compatibility.compat;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.attachment.CompatibilityAttachments;
import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Server-authoritative switch for SSC capability suspension. The server derives it from the
 * server config and the two current form states, then NeoForge synchronizes the resulting flag to
 * the owner and tracking clients. Gameplay and client prediction only read that synchronized flag.
 */
public final class SscAbilityAuthority {
    private SscAbilityAuthority() {
    }

    /** Server-side input for the rule; clients never run this to decide their own state. */
    public static boolean shouldSuspend(Player player) {
        return player != null && CompatibilityConfig.SPEC.isLoaded()
                && AbilityAuthorityRules.shouldSuspend(
                        CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get(),
                        DragonStateProvider.isDragon(player),
                        SscFormState.isNonOriginalForm(player)
                );
    }

    /** True on the logical server after reconciliation and on clients after attachment sync. */
    public static boolean isSuspended(Player player) {
        return player != null && player.getExistingData(attachment()).orElse(false);
    }

    /**
     * Recomputes the derived flag on the logical server. The attachment is switched before the
     * controller runs, so filtered queries already see the new authority during cleanup/restore.
     *
     * @return whether the synchronized state changed
     */
    public static boolean reconcile(Player player) {
        if (player == null || player.level().isClientSide()) {
            return false;
        }

        boolean desired = shouldSuspend(player);
        boolean current = isSuspended(player);
        if (current == desired) {
            return false;
        }

        player.setData(attachment(), desired);
        if (desired) {
            SscAbilitySuspension.suspend(player);
        } else {
            SscAbilitySuspension.resume(player);
        }
        DS_SSC_Compatibility.LOGGER.debug(
                "Shape Shifter Curse abilities for {} are now {}", player.getName().getString(),
                desired ? "suspended" : "active"
        );
        return true;
    }

    private static AttachmentType<Boolean> attachment() {
        return CompatibilityAttachments.SSC_ABILITIES_SUSPENDED.get();
    }
}
