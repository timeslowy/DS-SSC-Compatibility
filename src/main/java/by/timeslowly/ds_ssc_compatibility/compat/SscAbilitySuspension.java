package by.timeslowly.ds_ssc_compatibility.compat;

import by.timeslowly.ds_ssc_compatibility.DS_SSC_Compatibility;
import by.timeslowly.ds_ssc_compatibility.mixin.ApoliPowerHolderAccessor;
import by.timeslowly.ds_ssc_compatibility.mixin.ApoliTogglePowerAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Reversible, in-memory capability suspension for Shape Shifter Curse's Apoli powers.
 *
 * The held Power objects, their sources and their serialized data are never deleted. Gameplay
 * queries and Apoli's server tick stop seeing the owned powers, while a small set of power families
 * that materialize state outside the power object is explicitly quiesced and re-attached. Generic
 * onGained/onLost callbacks are intentionally not replayed on resume: several of them grant
 * equipment, refill resources or drop an inventory and would duplicate destructive or rewarding
 * side effects. A grant that happens while already suspended is reconciled immediately after
 * Apoli's normal callbacks, before control returns to gameplay.
 */
public final class SscAbilitySuspension {
    private static final Set<String> NEVER_SUSPEND = Set.of(
            // Eating rules already have their own authority switch; never couple the two options.
            "io.github.apace100.apoli.power.ModifyFoodPower",
            // Core mana registration stays intact; only individual Apoli mana modifiers are suspended.
            "net.onixary.shapeShifterCurseFabric.additional_power.ManaTypePower",
            // Pehkui-backed shape traits are owned by the existing size authority, not this switch.
            "net.onixary.shapeShifterCurseFabric.additional_power.ConditionScalePower",
            "net.onixary.shapeShifterCurseFabric.additional_power.CrawlingPower",
            "net.onixary.shapeShifterCurseFabric.additional_power.ModifyStepHeightPower"
    );

    private static final Map<LivingEntity, SuspendedPowerSet> SUSPENDED = new WeakHashMap<>();
    /** Set only while our own adapter is invoking a lifecycle method on an otherwise hidden power. */
    private static final ThreadLocal<Boolean> INTERNAL_LIFECYCLE = ThreadLocal.withInitial(() -> false);
    private static volatile Object powerHolderKey;
    private static volatile Method powerHolderGet;
    private static volatile Method powerGetType;
    private static volatile Method powerTypeGetIdentifier;
    private static volatile boolean reflectionUnavailable;

    private SscAbilitySuspension() {
    }

    /** Lets Apoli's syncPower inside a quiesce/restore callback find the power it is synchronizing. */
    public static boolean isInternalLifecycleLookup() {
        return INTERNAL_LIFECYCLE.get();
    }

    /** Hot path used by the Power.isActive hook, which does not already hold the raw maps. */
    public static boolean isEffectSuppressed(LivingEntity owner, Object power) {
        if (!(owner instanceof Player player) || power == null || !SscAbilityAuthority.isSuspended(player)) {
            return false;
        }
        ApoliPowerHolderAccessor holder = rawHolder(owner);
        return holder != null && isEffectSuppressed(owner, power, holder);
    }

    /** Hot path used by PowerHolderComponentImpl's filtered reads. */
    public static boolean isEffectSuppressed(LivingEntity owner, Object power, ApoliPowerHolderAccessor holder) {
        if (!(owner instanceof Player player) || power == null || !SscAbilityAuthority.isSuspended(player)) {
            return false;
        }
        if (NEVER_SUSPEND.contains(power.getClass().getName())) {
            return false;
        }
        // On a remote client the synced flag can be consumed before any controller transition ran
        // locally, so the reflection handles may not have been initialized yet.
        if (powerGetType == null) {
            rawHolder(owner);
        }
        if (powerGetType == null) {
            return false;
        }
        try {
            Object type = powerGetType.invoke(power);
            ResourceLocation typeId = (ResourceLocation) powerTypeGetIdentifier.invoke(type);
            List<ResourceLocation> sources = holder.dssc$getRawSources().get(type);
            return ApoliPowerOwnershipRules.belongsToShapeShifterCurse(typeId, sources);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            DS_SSC_Compatibility.LOGGER.error("Could not classify Apoli power {}", power.getClass().getName(), exception);
            return false;
        }
    }

    /** Reconciliation after a synchronous SSC grant while already suspended. */
    public static void afterPowerAdded(LivingEntity owner) {
        if (!(owner instanceof Player player) || owner.level().isClientSide || !SscAbilityAuthority.isSuspended(player)) {
            return;
        }
        ApoliPowerHolderAccessor holder = rawHolder(owner);
        if (holder == null) {
            return;
        }
        List<Object> newlyMaterialized = new ArrayList<>();
        synchronized (SUSPENDED) {
            SuspendedPowerSet held = state(player);
            for (Object power : holder.dssc$getRawPowers().values()) {
                if (isEffectSuppressed(owner, power, holder) && held.add(power)) {
                    newlyMaterialized.add(power);
                }
            }
        }
        for (Object power : newlyMaterialized) {
            quiesce(player, power);
        }
    }

    /** Entering suspension: clean up already-materialized state without touching the power records. */
    public static void suspend(Player player) {
        if (player.level().isClientSide) {
            return;
        }
        ApoliPowerHolderAccessor holder = rawHolder(player);
        if (holder == null) {
            return;
        }
        List<Object> newlyHeld = new ArrayList<>();
        synchronized (SUSPENDED) {
            SuspendedPowerSet held = state(player);
            for (Object power : holder.dssc$getRawPowers().values()) {
                if (isEffectSuppressed(player, power, holder) && held.add(power)) {
                    newlyHeld.add(power);
                }
            }
        }
        for (Object power : newlyHeld) {
            quiesce(player, power);
        }
    }

    /** Leaving suspension: only re-attach the families that were explicitly quiesced. */
    public static void resume(Player player) {
        if (player.level().isClientSide) {
            return;
        }
        SuspendedPowerSet held;
        synchronized (SUSPENDED) {
            held = SUSPENDED.remove(player);
        }
        if (held == null) {
            return;
        }
        ApoliPowerHolderAccessor holder = rawHolder(player);
        if (holder == null) {
            return;
        }
        for (Object power : holder.dssc$getRawPowers().values()) {
            if (held.contains(power)) {
                restore(power);
            }
        }
    }

    /** Drops transient bookkeeping when a server player disconnects. Raw Apoli data is untouched. */
    public static void forget(Player player) {
        synchronized (SUSPENDED) {
            SUSPENDED.remove(player);
        }
    }

    private static void quiesce(Player player, Object power) {
        String className = power.getClass().getName();
        switch (className) {
            // Persistent attribute modifiers installed in onAdded/onRemoved.
            case "io.github.apace100.apoli.power.AttributePower" -> invoke(power, "onRemoved");
            case "io.github.apace100.apoli.power.ConditionedAttributePower" -> invoke(power, "removeMods");
            case "net.onixary.shapeShifterCurseFabric.additional_power.DelayAttributePower" -> invoke(power, "removeMods");
            // ManaUtils keeps these modifiers in a separate registry, not on an AttributeInstance.
            case "net.onixary.shapeShifterCurseFabric.additional_power.ManaAttributePower" -> invoke(power, "onLost");
            // Effects that are explicitly applied/removed by a power are restored on the way out.
            case "net.onixary.shapeShifterCurseFabric.additional_power.ApplyEffectPower" -> {
                invoke(power, "onRemoved");
                setField(power, "isApplied", false);
            }
            // Transient actions must not remain latched while their ticking is suspended.
            case "net.onixary.shapeShifterCurseFabric.additional_power.ChargePower" -> invoke(power, "onRemoved");
            case "net.onixary.shapeShifterCurseFabric.additional_power.FrostDivePower" -> invoke(power, "onRemoved");
            case "net.onixary.shapeShifterCurseFabric.additional_power.TargetPouncePower" -> invoke(power, "onRemoved");
            case "net.onixary.shapeShifterCurseFabric.additional_power.SurfaceGrapplePower" -> invoke(power, "onRemoved");
            case "net.onixary.shapeShifterCurseFabric.additional_power.WaterExplosionSkillPower" -> setField(power, "currentTick", 0);
            case "net.onixary.shapeShifterCurseFabric.additional_power.LevitatePower" -> {
                // Only clear the shared gravity flag if this power actually owns the levitation.
                if (Boolean.TRUE.equals(fieldValue(power, "isLevitate"))
                        || Boolean.TRUE.equals(fieldValue(power, "wasActiveLastTick"))
                        || Boolean.TRUE.equals(fieldValue(power, "isKeyActive"))) {
                    invoke(power, "onRemoved");
                }
                setField(power, "isLevitate", false);
                setField(power, "wasActiveLastTick", false);
                setField(power, "isKeyActive", false);
                setField(power, "ascendProgress", 0);
            }
            default -> { }
        }
        forceToggleOff(power);
        DS_SSC_Compatibility.LOGGER.debug("Suspended SSC power {} for {}", className, player.getScoreboardName());
    }

    private static void restore(Object power) {
        switch (power.getClass().getName()) {
            case "io.github.apace100.apoli.power.AttributePower" -> invoke(power, "onAdded");
            case "io.github.apace100.apoli.power.ConditionedAttributePower" -> {
                if (Boolean.TRUE.equals(invokeForResult(power, "isActive"))) {
                    invoke(power, "addMods");
                }
            }
            case "net.onixary.shapeShifterCurseFabric.additional_power.ManaAttributePower" -> invoke(power, "onAdded");
            case "net.onixary.shapeShifterCurseFabric.additional_power.DelayAttributePower" -> {
                Object active = invokeForResult(power, "isActive");
                if (Boolean.TRUE.equals(active)) {
                    invoke(power, "addMods");
                }
            }
            // ApplyEffectPower re-evaluates in its own tick once isApplied has been cleared.
            // Charges, toggles and transient skills deliberately do not resume.
            default -> { }
        }
    }

    private static void forceToggleOff(Object power) {
        if (power instanceof ApoliTogglePowerAccessor toggle) {
            toggle.dssc$setToggleActive(false);
        }
    }

    private static Object invokeForResult(Object target, String methodName) {
        boolean previous = INTERNAL_LIFECYCLE.get();
        INTERNAL_LIFECYCLE.set(true);
        try {
            return findMethod(target.getClass(), methodName).invoke(target);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logFailure(target, methodName, exception);
            return null;
        } finally {
            INTERNAL_LIFECYCLE.set(previous);
        }
    }

    private static void invoke(Object target, String methodName) {
        invokeForResult(target, methodName);
    }

    private static Method findMethod(Class<?> type, String name) throws NoSuchMethodException {
        Method method = type.getMethod(name);
        method.setAccessible(true);
        return method;
    }

    private static void setField(Object target, String fieldName, Object value) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logFailure(target, "set field " + fieldName, exception);
        }
    }

    private static Object fieldValue(Object target, String fieldName) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logFailure(target, "read field " + fieldName, exception);
            return null;
        }
    }

    private static void logFailure(Object target, String action, Throwable failure) {
        Throwable cause = failure instanceof InvocationTargetException invocation && invocation.getCause() != null
                ? invocation.getCause() : failure;
        DS_SSC_Compatibility.LOGGER.error("Failed to {} on suspended power {}", action, target.getClass().getName(), cause);
    }

    private static SuspendedPowerSet state(Player player) {
        return SUSPENDED.computeIfAbsent(player, ignored -> new SuspendedPowerSet());
    }

    private static ApoliPowerHolderAccessor rawHolder(LivingEntity owner) {
        if (reflectionUnavailable) {
            return null;
        }
        try {
            if (powerHolderKey == null) {
                synchronized (SscAbilitySuspension.class) {
                    if (powerHolderKey == null) {
                        Class<?> holderClass = Class.forName(
                                "io.github.apace100.apoli.component.PowerHolderComponent",
                                true, SscAbilitySuspension.class.getClassLoader()
                        );
                        powerHolderKey = holderClass.getField("KEY").get(null);
                        powerHolderGet = powerHolderKey.getClass().getMethod("get", Object.class);
                        powerGetType = Class.forName("io.github.apace100.apoli.power.Power", false,
                                SscAbilitySuspension.class.getClassLoader()).getMethod("getType");
                        powerTypeGetIdentifier = Class.forName("io.github.apace100.apoli.power.PowerType", false,
                                SscAbilitySuspension.class.getClassLoader()).getMethod("getIdentifier");
                    }
                }
            }
            Object holder = powerHolderGet.invoke(powerHolderKey, owner);
            return holder instanceof ApoliPowerHolderAccessor accessor ? accessor : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            reflectionUnavailable = true;
            DS_SSC_Compatibility.LOGGER.error("Apoli power holder is unavailable; SSC ability suspension is disabled", exception);
            return null;
        }
    }

    /** Weak value references keep this bookkeeping from pinning a logged-out Power (and its owner). */
    private static final class SuspendedPowerSet {
        private final List<WeakReference<Object>> held = new ArrayList<>();

        boolean add(Object power) {
            held.removeIf(reference -> reference.get() == null);
            for (WeakReference<Object> reference : held) {
                if (reference.get() == power) {
                    return false;
                }
            }
            held.add(new WeakReference<>(power));
            return true;
        }

        boolean contains(Object power) {
            for (WeakReference<Object> reference : held) {
                if (reference.get() == power) {
                    return true;
                }
            }
            return false;
        }
    }
}
