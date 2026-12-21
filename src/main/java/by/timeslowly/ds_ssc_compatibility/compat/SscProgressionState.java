package by.timeslowly.ds_ssc_compatibility.compat;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Clears Shape Shifter Curse's pending cursed-moon reversal bookkeeping when suppression takes
 * effect mid-event. The current form is deliberately left untouched.
 */
public final class SscProgressionState {
    private static final String COMPONENT_CLASS =
            "net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent";

    private static volatile Lookup lookup;
    private static volatile boolean lookupFailed;

    private SscProgressionState() {
    }

    public static void clearPendingCursedMoonState(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !SscProgressionGate.shouldSuppress(player)) {
            return;
        }

        Lookup resolved = lookup();
        if (resolved == null) {
            return;
        }

        try {
            Object key = resolved.componentKey().get(null);
            Object component = resolved.componentGet().invoke(key, serverPlayer);
            if (component == null) {
                return;
            }

            boolean applied = resolved.cursedMoonApplied().getBoolean(component);
            Object before = resolved.beforeCursedMoonForm().get(component);
            Object after = resolved.afterCursedMoonForm().get(component);
            if (!applied && before == null && after == null) {
                return;
            }

            resolved.cursedMoonApplied().setBoolean(component, false);
            resolved.beforeCursedMoonForm().set(component, null);
            resolved.afterCursedMoonForm().set(component, null);
            // An online ServerPlayer always has a connection. Offline/test-only instances may not;
            // in that case there is no client state to update and the cleared snapshot is enough.
            if (serverPlayer.connection != null) {
                resolved.sync().invoke(component);
            }
            DS_SSC_Compatibility.LOGGER.debug(
                    "Cleared pending Shape Shifter Curse cursed-moon reversal for {}",
                    serverPlayer.getScoreboardName()
            );
        } catch (ReflectiveOperationException | RuntimeException exception) {
            DS_SSC_Compatibility.LOGGER.error(
                    "Could not clear Shape Shifter Curse cursed-moon state for {}",
                    serverPlayer.getScoreboardName(), exception
            );
        }
    }

    private static Lookup lookup() {
        Lookup current = lookup;
        if (current != null || lookupFailed) {
            return current;
        }

        synchronized (SscProgressionState.class) {
            if (lookup != null || lookupFailed) {
                return lookup;
            }

            try {
                Class<?> componentClass = Class.forName(
                        COMPONENT_CLASS, false, SscProgressionState.class.getClassLoader()
                );
                Field componentKey = componentClass.getField("COMPONENT");
                Method componentGet = componentKey.getType().getMethod("get", Object.class);
                lookup = new Lookup(
                        componentKey,
                        componentGet,
                        componentClass.getField("isCursedMoonApplied"),
                        componentClass.getField("BeforeCursedMoonAppliedForm"),
                        componentClass.getField("AfterCursedMoonAppliedForm"),
                        componentClass.getMethod("sync")
                );
            } catch (ReflectiveOperationException | LinkageError exception) {
                lookupFailed = true;
                DS_SSC_Compatibility.LOGGER.error(
                        "Shape Shifter Curse form component is unavailable; cursed-moon state cleanup is disabled",
                        exception
                );
            }

            return lookup;
        }
    }

    private record Lookup(
            Field componentKey,
            Method componentGet,
            Field cursedMoonApplied,
            Field beforeCursedMoonForm,
            Field afterCursedMoonForm,
            Method sync
    ) {
    }
}
