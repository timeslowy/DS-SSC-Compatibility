package by.timeslowly.ds_ssc_compatibility.compat;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;

/**
 * Decides whether an Apoli power is part of the Shape Shifter Curse capability set that the
 * compatibility switch owns. Dragon Survival does not use Apoli powers, and other Origins/Apoli
 * addons share the same power holder, so this must be provenance based rather than a global gate.
 */
public final class ApoliPowerOwnershipRules {
    public static final String SSC_NAMESPACE = "shape-shifter-curse";

    private ApoliPowerOwnershipRules() {
    }

    /**
     * Form powers, extra powers and perks are granted with the current SSC Origin id as their
     * source. An accessory's own powers use the item id as source and deliberately remain outside
     * this first-stage gate. A power explicitly defined by SSC that also has a non-SSC source is
     * still SSC content; a generic Apoli/Origins power shared with an independent source is kept
     * so this mod never switches off another addon's contribution.
     */
    public static boolean belongsToShapeShifterCurse(ResourceLocation powerType, Collection<ResourceLocation> sources) {
        if (powerType == null || sources == null || sources.isEmpty()) {
            return false;
        }

        boolean hasSscSource = false;
        boolean hasIndependentSource = false;
        for (ResourceLocation source : sources) {
            if (source != null && SSC_NAMESPACE.equals(source.getNamespace())) {
                hasSscSource = true;
            } else {
                hasIndependentSource = true;
            }
        }

        if (!hasSscSource) {
            return false;
        }
        return !hasIndependentSource || SSC_NAMESPACE.equals(powerType.getNamespace());
    }
}
