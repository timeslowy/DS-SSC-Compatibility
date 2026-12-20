package by.timeslowly.ds_ssc_compatibility.attachment;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Small, derived state shared by both logical sides. It is deliberately not persisted or copied on
 * death: the server recomputes it from the two forms after login and respawn.
 */
public final class CompatibilityAttachments {
    public static final DeferredRegister<AttachmentType<?>> REGISTRY =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, DS_SSC_Compatibility.MODID);

    /**
     * True only when the server has placed this player under Dragon Survival's size authority.
     * NeoForge sends updates to the player and to every client tracking that player.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> DRAGON_SIZE_AUTHORITY =
            REGISTRY.register("dragon_size_authority", () -> AttachmentType.builder(() -> false)
                    .sync(ByteBufCodecs.BOOL)
                    .build());

    /**
     * Server-authoritative answer to whether this player's Shape Shifter Curse powers are currently
     * suspended. It is derived from the server config and both form states, never stored on disk.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> SSC_ABILITIES_SUSPENDED =
            REGISTRY.register("ssc_abilities_suspended", () -> AttachmentType.builder(() -> false)
                    .sync(ByteBufCodecs.BOOL)
                    .build());

    private CompatibilityAttachments() {
    }
}
