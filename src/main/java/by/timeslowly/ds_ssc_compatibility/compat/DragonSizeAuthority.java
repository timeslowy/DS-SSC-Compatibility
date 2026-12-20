package by.timeslowly.ds_ssc_compatibility.compat;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.attachment.CompatibilityAttachments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Server-authoritative switch used by both gameplay and client presentation. While active,
 * Pehkui must not contribute any effective scaling to this player; Dragon Survival's own size
 * calculation remains the only source. Pehkui's stored scale data is never modified.
 */
public final class DragonSizeAuthority {
    /** The multiplicative identity returned to Pehkui consumers while Dragon Survival owns size. */
    public static final float NEUTRAL_SCALE = 1.0F;

    private DragonSizeAuthority() {
    }

    /** Server-side input for the rule; clients only read the synchronized result. */
    public static boolean shouldArbitrate(Player player) {
        return player != null && DragonSizeAuthorityRules.shouldArbitrate(
                DragonStateProvider.isDragon(player),
                SscFormState.isNonOriginalForm(player)
        );
    }

    /** Safe on both sides and cheap enough for Pehkui's per-read hook. */
    public static boolean isActive(Entity entity) {
        return entity instanceof Player player && player.getExistingData(attachment()).orElse(false);
    }

    /**
     * Recomputes the derived state on the logical server and refreshes dimensions on a real
     * transition. setData also synchronizes the new value to the owner and tracking clients.
     *
     * @return whether the authority state changed
     */
    public static boolean reconcile(Player player) {
        boolean desired = shouldArbitrate(player);
        boolean current = player.getExistingData(attachment()).orElse(false);
        if (current == desired) {
            return false;
        }

        player.setData(attachment(), desired);
        // The still-dragon player may shrink again immediately after leaving coexistence (or grow
        // when entering it), so the server must not wait for some unrelated dimension refresh.
        player.refreshDimensions();
        DS_SSC_Compatibility.LOGGER.debug(
                "Dragon Survival size authority for {} is now {}", player.getGameProfile().getName(), desired
        );
        return true;
    }

    private static AttachmentType<Boolean> attachment() {
        return CompatibilityAttachments.DRAGON_SIZE_AUTHORITY.get();
    }
}
