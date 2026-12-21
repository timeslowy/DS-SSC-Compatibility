package by.timeslowly.ds_ssc_compatibility.compat;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/**
 * Reads Shape Shifter Curse's current form through a narrow, optional link.
 * <p>
 * Shape Shifter Curse is loaded from a Fabric jar through Sinytra Connector. This compatibility
 * mod is a native NeoForge mod, so it must not compile against Shape Shifter Curse's Yarn-named
 * classes. The method names used here are independent of Minecraft mappings and exist in both
 * Shape Shifter Curse 1.10.1.0 and the newer local source tree.
 */
public final class SscFormState {
    private static final String FORM_UTILS_CLASS = "net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils";
    private static final String FORM_CLASS = "net.onixary.shapeShifterCurseFabric.player_form.IForm";
    private static final String SSC_NAMESPACE = "shape-shifter-curse";

    private static volatile Lookup lookup;
    private static volatile boolean lookupFailed;

    private SscFormState() {
    }

    public static boolean isNonOriginalForm(Player player) {
        ResourceLocation id = currentFormId(player);
        if (id == null) {
            return false;
        }

        if (!SSC_NAMESPACE.equals(id.getNamespace())) {
            return true;
        }

        return !("original_before_enable".equals(id.getPath()) || "original_shifter".equals(id.getPath()));
    }

    /**
     * True for every Shape Shifter Curse form except the pre-enable state. This includes the
     * original_shifter form, so a dragon cannot use catalysts or the cursed moon to enter the
     * first non-original form.
     */
    public static boolean hasEnabledForm(Player player) {
        ResourceLocation id = currentFormId(player);
        if (id == null) {
            return false;
        }
        return !(SSC_NAMESPACE.equals(id.getNamespace()) && "original_before_enable".equals(id.getPath()));
    }

    private static ResourceLocation currentFormId(Player player) {
        if (player == null) {
            return null;
        }

        Lookup resolved = lookup();
        if (resolved == null) {
            return null;
        }

        try {
            Object form = resolved.getPlayerForm().invoke(null, player);
            if (form == null) {
                return null;
            }

            Object rawId = resolved.getFormId().invoke(form);
            return rawId instanceof ResourceLocation id ? id : null;
        } catch (ReflectiveOperationException | LinkageError exception) {
            DS_SSC_Compatibility.LOGGER.error("Could not read Shape Shifter Curse current form", exception);
            return null;
        }
    }

    private static Lookup lookup() {
        Lookup current = lookup;
        if (current != null || lookupFailed) {
            return current;
        }

        synchronized (SscFormState.class) {
            if (lookup != null || lookupFailed) {
                return lookup;
            }

            try {
                ClassLoader loader = SscFormState.class.getClassLoader();
                Class<?> formUtils = Class.forName(FORM_UTILS_CLASS, false, loader);
                Class<?> formClass = Class.forName(FORM_CLASS, false, loader);
                lookup = new Lookup(
                        formUtils.getMethod("getPlayerForm", Player.class),
                        formClass.getMethod("getFormID")
                );
            } catch (ReflectiveOperationException | LinkageError exception) {
                lookupFailed = true;
                DS_SSC_Compatibility.LOGGER.error(
                        "Shape Shifter Curse form API is unavailable; form-dependent compatibility is disabled", exception
                );
            }

            return lookup;
        }
    }

    private record Lookup(Method getPlayerForm, Method getFormId) {
    }
}
