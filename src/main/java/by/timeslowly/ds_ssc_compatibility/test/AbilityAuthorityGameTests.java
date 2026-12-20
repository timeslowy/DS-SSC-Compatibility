package by.timeslowly.ds_ssc_compatibility.test;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.timeslowly.ds_ssc_compatibility.compat.SscAbilityAuthority;
import by.timeslowly.ds_ssc_compatibility.compat.SscFormState;
import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import by.timeslowly.ds_ssc_compatibility.mixin.ApoliPowerHolderAccessor;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/**
 * Runtime checks against the actual Apoli fork loaded by Connector. The fixtures use real SSC
 * power definitions and real Apoli Power instances, not stand-in predicates, so the assertions
 * exercise the transformed holder, active lookup, callbacks and external attribute state.
 */
@GameTestHolder("ds_ssc_compatibility")
@PrefixGameTestTemplate(false)
public final class AbilityAuthorityGameTests {
    private static final String SSC_NAMESPACE = "shape-shifter-curse";
    private static final ResourceLocation SSC_SOURCE = id("shape-shifter-curse:form_bat_0");
    private static final ResourceLocation ACCESSORY_SOURCE = id("some_addon:test_accessory");
    private static final String SSC_POWER_PACKAGE = "net.onixary.shapeShifterCurseFabric.additional_power.";
    private static final String APOLI_POWER_PACKAGE = "io.github.apace100.apoli.power.";

    private AbilityAuthorityGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void authorityRequiresDisabledSwitchAndBothCurrentForms(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertFalse(SscAbilityAuthority.shouldSuspend(player), "A formless player must never be suspended");
            setSscForm(player, "bat_0");
            helper.assertTrue(SscFormState.isNonOriginalForm(player), "The SSC fixture must be non-original");
            helper.assertFalse(SscAbilityAuthority.shouldSuspend(player), "SSC alone must keep its own abilities");
            helper.assertFalse(SscAbilityAuthority.reconcile(player), "SSC-only must not enter suspension");

            setDragonState(helper, player);
            helper.assertTrue(SscAbilityAuthority.shouldSuspend(player), "Disabled switch plus both forms must suspend");
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must enter suspension");
            helper.assertTrue(SscAbilityAuthority.isSuspended(player), "The server attachment must hold the suspended state");
            helper.assertFalse(SscAbilityAuthority.reconcile(player), "Reconcile must be idempotent");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertFalse(SscAbilityAuthority.shouldSuspend(player), "The default-allowed switch must never suspend");
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must leave suspension");
            helper.assertFalse(SscAbilityAuthority.isSuspended(player), "The synchronized flag must clear");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexisting player must suspend again");
            setSscForm(player, "original_shifter");
            helper.assertFalse(SscAbilityAuthority.shouldSuspend(player), "SSC original form is outside coexistence");
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Returning to an original form must restore SSC");
            helper.assertFalse(SscAbilityAuthority.isSuspended(player), "Original form must not stay suspended");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void attributeStateIsQuiescedAndRestoredWithoutRemovingPower(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);
            float baseMaxHealth = player.getMaxHealth();

            Object attributeType = powerType("five_hearts");
            helper.assertTrue(addPower(holder, attributeType, SSC_SOURCE), "Fixture power must be granted");
            Object attributePower = rawPowers(holder).get(attributeType);
            helper.assertTrue(attributePower.getClass().getName().equals(APOLI_POWER_PACKAGE + "AttributePower"),
                    "five_hearts must instantiate Apoli AttributePower");
            helper.assertTrue(isActive(attributePower), "An allowed SSC attribute power must be active");
            helper.assertTrue(filteredContains(holder, attributePower), "Allowed power must be visible to gameplay queries");
            assertNear(helper, player.getMaxHealth(), baseMaxHealth - 10.0F, "The -10 health modifier must initially apply");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must suspend the holder");
            helper.assertTrue(rawPowers(holder).get(attributeType) == attributePower,
                    "Suspension must not replace or remove the stored power instance");
            helper.assertTrue(rawSources(holder).get(attributeType).contains(SSC_SOURCE),
                    "Suspension must preserve the original SSC grant source");
            helper.assertFalse(filteredContains(holder, attributePower), "Suspended power must be absent from every gameplay query");
            helper.assertTrue(getPower(holder, attributeType) == null, "Active-power lookup must not return a suspended power");
            helper.assertFalse(isActive(attributePower), "A suspended power must report itself inactive");
            assertNear(helper, player.getMaxHealth(), baseMaxHealth, "The materialized health modifier must be removed");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must resume the holder");
            helper.assertTrue(rawPowers(holder).get(attributeType) == attributePower, "Resume must keep the same instance");
            helper.assertTrue(filteredContains(holder, attributePower), "Restored power must be visible again");
            helper.assertTrue(getPower(holder, attributeType) == attributePower, "Active lookup must work after restore");
            helper.assertTrue(isActive(attributePower), "Restored power must be active");
            assertNear(helper, player.getMaxHealth(), baseMaxHealth - 10.0F, "The modifier must be restored exactly once");
            SscAbilityAuthority.reconcile(player);
            assertNear(helper, player.getMaxHealth(), baseMaxHealth - 10.0F, "Idempotent reconcile must not stack the modifier");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ownershipScopeKeepsAccessoriesFoodAndCoreManaUntouched(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Fixture must be suspended");
            float baseMaxHealth = player.getMaxHealth();

            Object attributeType = powerType("five_hearts");
            helper.assertTrue(addPower(holder, attributeType, ACCESSORY_SOURCE), "Accessory-granted fixture must be accepted");
            Object accessoryPower = rawPowers(holder).get(attributeType);
            helper.assertTrue(filteredContains(holder, accessoryPower), "An item-id-only grant must stay outside the SSC ability gate");
            helper.assertTrue(isActive(accessoryPower), "An accessory's own power must stay active");
            assertNear(helper, player.getMaxHealth(), baseMaxHealth - 10.0F, "Accessory attribute contribution must stay effective");

            Object foodType = powerType("form_carnivore");
            helper.assertTrue(addPower(holder, foodType, SSC_SOURCE), "Food fixture must be granted");
            Object foodPower = rawPowers(holder).get(foodType);
            helper.assertTrue(foodPower.getClass().getName().equals(APOLI_POWER_PACKAGE + "ModifyFoodPower"),
                    "form_carnivore must instantiate ModifyFoodPower");
            helper.assertTrue(filteredContains(holder, foodPower), "Food arbitration must remain owned by foodAuthority");
            helper.assertTrue(isActive(foodPower), "Eating rules must not be suspended by the ability switch");

            Object manaType = powerType("form_spider_0_mana");
            helper.assertTrue(addPower(holder, manaType, SSC_SOURCE), "Mana type fixture must be granted");
            Object manaPower = rawPowers(holder).get(manaType);
            helper.assertTrue(filteredContains(holder, manaPower), "Core mana type registration must remain active");
            helper.assertTrue(isActive(manaPower), "Core mana registration must stay active");

            Object suspendedType = powerType("form_bat_sound_key");
            helper.assertTrue(addPower(holder, suspendedType, SSC_SOURCE), "Ordinary SSC fixture must be granted");
            Object suspendedPower = rawPowers(holder).get(suspendedType);
            helper.assertFalse(filteredContains(holder, suspendedPower), "Ordinary SSC form power must be suspended");
            helper.assertFalse(isActive(suspendedPower), "Ordinary SSC form power must be inactive");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void newAttributeGrantWhileSuspendedIsImmediatelyInertAndRestoresLater(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Fixture must be suspended");
            float baseMaxHealth = player.getMaxHealth();

            Object attributeType = powerType("five_hearts");
            helper.assertTrue(addPower(holder, attributeType, SSC_SOURCE), "A form can still grant a power while suspended");
            Object attributePower = rawPowers(holder).get(attributeType);
            helper.assertTrue(rawPowers(holder).containsKey(attributeType), "Grant must be recorded for later resume");
            helper.assertFalse(filteredContains(holder, attributePower), "Newly granted power must already be hidden");
            helper.assertTrue(getPower(holder, attributeType) == null, "Newly granted active power must not be usable yet");
            helper.assertFalse(isActive(attributePower), "Newly granted power must already be inactive");
            assertNear(helper, player.getMaxHealth(), baseMaxHealth, "State materialized during addPower must be cleaned before returning");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must resume the pending grant");
            helper.assertTrue(filteredContains(holder, attributePower), "Previously hidden grant must become visible");
            assertNear(helper, player.getMaxHealth(), baseMaxHealth - 10.0F, "Restore must attach the deferred attribute contribution once");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void powerTypeIsActiveLookupReturnsFalseInsteadOfDereferencingNull(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "axolotl_3");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);

            Object likeWaterType = powerType("like_water");
            helper.assertTrue(addPower(holder, likeWaterType, SSC_SOURCE), "LikeWater fixture must be granted");
            helper.assertTrue(hasPower(holder, likeWaterType), "The raw holder reports the allowed power as present");
            Object additionalReference = powerTypeReference(
                    "net.onixary.shapeShifterCurseFabric.additional_power.AdditionalPowers", "LIKE_WATER");
            helper.assertTrue(typeIsActive(additionalReference, player), "PowerType.isActive must work normally while allowed");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexisting Axolotl form must suspend");
            helper.assertTrue(rawPowers(holder).containsKey(likeWaterType), "The underlying LikeWater power must remain stored");
            helper.assertFalse(hasPower(holder, likeWaterType), "Single-argument hasPower must agree with filtered getPower");
            helper.assertTrue(getPower(holder, likeWaterType) == null, "Filtered getPower must hide the suspended power");
            helper.assertFalse(typeIsActive(additionalReference, player),
                    "PowerTypeReference.isActive must return false, not dereference a filtered getPower result");

            // This is the legacy reference used by SSC's LikeWaterMixin on LivingEntity.travel. It must
            // be equally safe whether or not the runtime resolves it to the holder's SSC power.
            Object originsReference = powerTypeReference(
                    "net.onixary.shapeShifterCurseFabric.integration.origins.power.OriginsPowerTypes", "LIKE_WATER");
            helper.assertFalse(typeIsActive(originsReference, player),
                    "The travel-hook legacy reference must not crash while the SSC power is hidden");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must restore");
            helper.assertTrue(hasPower(holder, likeWaterType), "Presence must be visible again after resume");
            helper.assertTrue(typeIsActive(additionalReference, player), "Allowed LikeWater must be active again");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void conditionedAttributeIsRemovedAndReattachedImmediately(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);
            double baseAttack = player.getAttribute(Attributes.ATTACK_DAMAGE).getValue();

            Object attackType = powerType("barehand_attack_up");
            helper.assertTrue(addPower(holder, attackType, SSC_SOURCE), "Conditioned attribute fixture must be granted");
            Object attackPower = rawPowers(holder).get(attackType);
            helper.assertTrue(attackPower.getClass().getName().equals(APOLI_POWER_PACKAGE + "ConditionedAttributePower"),
                    "barehand_attack_up must instantiate ConditionedAttributePower");
            invoke(attackPower, "tick");
            assertNear(helper, (float) player.getAttribute(Attributes.ATTACK_DAMAGE).getValue(), (float) (baseAttack + 7.0D),
                    "The empty-main-hand condition must install the attack modifier");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must suspend");
            helper.assertFalse(isActive(attackPower), "Conditioned power must be inactive under suspension");
            assertNear(helper, (float) player.getAttribute(Attributes.ATTACK_DAMAGE).getValue(), (float) baseAttack,
                    "Entering suspension must remove the already-installed conditioned modifier");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must restore");
            assertNear(helper, (float) player.getAttribute(Attributes.ATTACK_DAMAGE).getValue(), (float) (baseAttack + 7.0D),
                    "An active conditioned modifier must be reattached immediately on resume");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void activeToggleIsForcedOffAndDoesNotReturnOnResume(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);

            Object toggleType = powerType("toggle_clip_at_ledge");
            helper.assertTrue(addPower(holder, toggleType, SSC_SOURCE), "Toggle fixture must be granted");
            Object togglePower = rawPowers(holder).get(toggleType);
            helper.assertTrue(togglePower.getClass().getName().equals(APOLI_POWER_PACKAGE + "TogglePower"),
                    "Fixture must instantiate Apoli TogglePower");
            setField(togglePower, "isActive", true);
            helper.assertTrue(isActive(togglePower), "Fixture must have its toggle switched on before suspension");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must suspend");
            helper.assertFalse(booleanField(togglePower, "isActive"), "Entering suspension must clear the stored toggle state");
            helper.assertTrue(rawPowers(holder).get(toggleType) == togglePower, "Clearing a toggle must not remove the power");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must restore");
            helper.assertFalse(booleanField(togglePower, "isActive"), "An old toggle-on effect must not return automatically");
            helper.assertTrue(getPower(holder, toggleType) == togglePower, "The inactive toggle remains available for a deliberate new use");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void levitationClearsGravityOverrideAndDoesNotTakeControlAgain(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);

            Object levitateType = powerType("form_allay_sp_levitate");
            helper.assertTrue(addPower(holder, levitateType, SSC_SOURCE), "Levitation fixture must be granted");
            Object levitatePower = rawPowers(holder).get(levitateType);
            helper.assertTrue(levitatePower.getClass().getName().equals(SSC_POWER_PACKAGE + "LevitatePower"),
                    "Fixture must instantiate SSC LevitatePower");
            invoke(levitatePower, "onUse");
            invoke(levitatePower, "tick");
            helper.assertTrue(booleanField(levitatePower, "isLevitate"), "Allowed levitation input must start levitation");
            helper.assertTrue(player.isNoGravity(), "An active levitation skill owns the no-gravity flag");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must suspend");
            helper.assertFalse(player.isNoGravity(), "Suspension must clear levitation's external no-gravity state");
            helper.assertFalse(booleanField(levitatePower, "isLevitate"), "Levitation input state must be cleared");
            helper.assertFalse(booleanField(levitatePower, "wasActiveLastTick"), "A held input from before suspension must not survive");
            helper.assertTrue(rawPowers(holder).get(levitateType) == levitatePower, "Cleanup must keep the underlying power");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must resume");
            helper.assertFalse(player.isNoGravity(), "Old levitation must not resume by itself");
            helper.assertFalse(booleanField(levitatePower, "isLevitate"), "Resume must wait for fresh deliberate input");
            helper.assertTrue(getPower(holder, levitateType) == levitatePower, "Resumed levitation remains available for new input");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
            player.setNoGravity(false);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void appliedEffectsAreRemovedOnSuspendAndReapplyOnlyAfterResume(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);

            Object effectType = powerType("form_familiar_fox_2_low_mana_debuff");
            helper.assertTrue(addPower(holder, effectType, SSC_SOURCE), "Applied-effect fixture must be granted");
            Object effectPower = rawPowers(holder).get(effectType);
            helper.assertTrue(effectPower.getClass().getName().equals(SSC_POWER_PACKAGE + "ApplyEffectPower"),
                    "Fixture must instantiate SSC ApplyEffectPower");
            // The real condition depends on another SSC subsystem. The adapter being tested owns the
            // already-applied vanilla effects, so make the power's own condition unconditionally true
            // for this isolated mock player without touching that subsystem.
            @SuppressWarnings("unchecked")
            List<Object> conditions = (List<Object>) field(effectPower, "conditions").get(effectPower);
            conditions.clear();
            invoke(effectPower, "tick");
            helper.assertTrue(booleanField(effectPower, "isApplied"), "An allowed ApplyEffectPower must apply its effects");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "The power's blindness effect must be present while allowed");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must suspend");
            helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "Suspension must remove the effects materialized by this SSC power");
            helper.assertFalse(booleanField(effectPower, "isApplied"), "Applied flag must be reset so a later resume can apply exactly once");
            invoke(effectPower, "tick");
            helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "A stale tick reference must also be harmless while suspended");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must resume");
            helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), "Resume itself must not bypass the power's normal tick");
            invoke(effectPower, "tick");
            helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), "The resumed power must apply its effects again under normal ticking");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
            player.removeEffect(MobEffects.BLINDNESS);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void activeSkillCannotBeLookedUpOrUsedWhileSuspended(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Fixture must be suspended");

            Object activeType = powerType("form_bat_sound_key");
            helper.assertTrue(addPower(holder, activeType, SSC_SOURCE), "Active skill fixture must be granted while suspended");
            Object activePower = rawPowers(holder).get(activeType);
            helper.assertTrue(rawPowers(holder).containsKey(activeType), "Grant must still be recorded in raw bookkeeping");
            helper.assertTrue(filteredContains(holder, activePower) == false, "Suspended active skill must be hidden from the client list");
            helper.assertTrue(getPower(holder, activeType) == null, "Server active-power lookup must return null while suspended");
            setField(activePower, "lastUseTime", -1000L);
            tryUseActiveLikeServerPacket(holder, activeType);
            helper.assertTrue(longField(activePower, "lastUseTime") == -1000L, "A suspended skill must not start a cooldown or execute");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must resume");
            helper.assertTrue(getPower(holder, activeType) == activePower, "Allowed active lookup must find the same power");
            helper.assertTrue(filteredContains(holder, activePower), "Allowed client list must include the active power");
            tryUseActiveLikeServerPacket(holder, activeType);
            helper.assertTrue(longField(activePower, "lastUseTime") >= 0L, "An allowed active skill must still execute and start cooldown");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void inProgressChargeIsCancelledAndDoesNotAutoResume(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Object holder = holder(player);
        try {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            SscAbilityAuthority.reconcile(player);

            Object chargeType = powerType("form_spider_0_web_projectile");
            helper.assertTrue(addPower(holder, chargeType, SSC_SOURCE), "Charge fixture must be granted");
            Object chargePower = rawPowers(holder).get(chargeType);
            helper.assertTrue(chargePower.getClass().getName().equals(SSC_POWER_PACKAGE + "ChargePower"),
                    "Fixture must instantiate SSC ChargePower, got " + chargePower.getClass().getName());
            invoke(chargePower, "onUse");
            helper.assertTrue(booleanField(chargePower, "isCharging"), "Allowed charge must start");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(false);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Coexistence must suspend");
            helper.assertFalse(booleanField(chargePower, "isCharging"), "Entering suspension must cancel an in-progress charge");
            helper.assertTrue(rawPowers(holder).get(chargeType) == chargePower, "Charge cancellation must not remove power data");
            helper.assertTrue(getPower(holder, chargeType) == null, "Suspended charge cannot be looked up for onUse");
            tryUseActiveLikeServerPacket(holder, chargeType);
            helper.assertFalse(booleanField(chargePower, "isCharging"), "Suspended charge must not start again");

            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(true);
            helper.assertTrue(SscAbilityAuthority.reconcile(player), "Re-allowing must resume");
            helper.assertTrue(rawPowers(holder).get(chargeType) == chargePower, "Resume must keep the charge power instance");
            helper.assertFalse(booleanField(chargePower, "isCharging"), "Old transient charge must not auto-resume");
            helper.assertTrue(getPower(holder, chargeType) == chargePower, "Resumed charge can be used again normally");
        } finally {
            CompatibilityConfig.ALLOW_CONCURRENT_ABILITIES.set(oldSetting);
            SscAbilityAuthority.reconcile(player);
        }
        helper.succeed();
    }

    private static void tryUseActiveLikeServerPacket(Object holder, Object powerType) throws Exception {
        // Mirrors Apoli ModPacketsC2S.useActivePowers: only a non-null getPower result reaches onUse.
        Object power = getPower(holder, powerType);
        if (power != null) {
            invoke(power, "onUse");
        }
    }

    private static Object holder(Player player) throws Exception {
        Class<?> holderClass = Class.forName("io.github.apace100.apoli.component.PowerHolderComponent");
        Object key = holderClass.getField("KEY").get(null);
        return key.getClass().getMethod("get", Object.class).invoke(key, player);
    }

    private static ApoliPowerHolderAccessor raw(Object holder) {
        return (ApoliPowerHolderAccessor) holder;
    }

    private static Map<Object, Object> rawPowers(Object holder) {
        return raw(holder).dssc$getRawPowers();
    }

    private static Map<Object, List<ResourceLocation>> rawSources(Object holder) {
        return raw(holder).dssc$getRawSources();
    }

    private static Object powerType(String path) throws Exception {
        ResourceLocation id = id(SSC_NAMESPACE + ":" + path);
        Class<?> registry = Class.forName("io.github.apace100.apoli.power.PowerTypeRegistry");
        Object type = registry.getMethod("get", ResourceLocation.class).invoke(null, id);
        if (type == null) {
            throw new IllegalStateException("Missing Apoli power type fixture " + id);
        }
        return type;
    }

    private static boolean addPower(Object holder, Object type, ResourceLocation source) throws Exception {
        return (Boolean) invokeMethod(holder, "addPower",
                new Class<?>[]{load("io.github.apace100.apoli.power.PowerType"), ResourceLocation.class},
                new Object[]{type, source});
    }

    private static Object getPower(Object holder, Object type) throws Exception {
        return invokeMethod(holder, "getPower", new Class<?>[]{load("io.github.apace100.apoli.power.PowerType")}, new Object[]{type});
    }

    private static boolean hasPower(Object holder, Object type) throws Exception {
        return (Boolean) invokeMethod(holder, "hasPower", new Class<?>[]{load("io.github.apace100.apoli.power.PowerType")}, new Object[]{type});
    }

    private static boolean typeIsActive(Object powerTypeReference, Player player) throws Exception {
        return (Boolean) invokeMethod(powerTypeReference, "isActive", new Class<?>[]{Entity.class}, new Object[]{player});
    }

    private static Object powerTypeReference(String className, String fieldName) throws Exception {
        return Class.forName(className).getField(fieldName).get(null);
    }

    @SuppressWarnings("unchecked")
    private static boolean filteredContains(Object holder, Object power) throws Exception {
        List<Object> listed = (List<Object>) invokeMethod(holder, "getPowers", new Class<?>[0], new Object[0]);
        for (Object candidate : listed) {
            if (candidate == power) {
                return true;
            }
        }
        return false;
    }

    private static boolean isActive(Object power) throws Exception {
        return (Boolean) invokeMethod(power, "isActive", new Class<?>[0], new Object[0]);
    }

    private static void invoke(Object target, String methodName, Object... arguments) throws Exception {
        Class<?>[] types = new Class<?>[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            types[i] = arguments[i].getClass();
        }
        invokeMethod(target, methodName, types, arguments);
    }

    private static Object invokeMethod(Object target, String name, Class<?>[] parameterTypes, Object[] arguments) throws Exception {
        try {
            Method method = target.getClass().getMethod(name, parameterTypes);
            method.setAccessible(true);
            return method.invoke(target, arguments);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof Exception checked) {
                throw checked;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw exception;
        }
    }

    private static Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    private static long longField(Object target, String name) throws Exception {
        return field(target, name).getLong(target);
    }

    private static boolean booleanField(Object target, String name) throws Exception {
        return field(target, name).getBoolean(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = field(target, name);
        if (value instanceof Long longValue) {
            field.setLong(target, longValue);
        } else {
            field.set(target, value);
        }
    }

    private static Field field(Object target, String name) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // Keep looking in the superclass that actually declares the state.
            }
        }
        throw new NoSuchFieldException(name + " on " + target.getClass().getName());
    }

    private static void assertNear(GameTestHelper helper, float actual, float expected, String message) {
        if (Math.abs(actual - expected) > 0.001F) {
            helper.fail(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static ResourceLocation id(String value) {
        return ResourceLocation.parse(value);
    }

    private static void setDragonState(GameTestHelper helper, Player player) throws Exception {
        var registry = helper.getLevel().registryAccess().registryOrThrow(DragonSpecies.REGISTRY);
        Holder<DragonSpecies> caveDragon = registry.holders()
                .filter(holder -> holder.key().location().getPath().equals("cave_dragon"))
                .findFirst().orElseThrow();
        DragonStateHandler handler = DragonStateProvider.getData(player);
        setField(handler, "dragonSpecies", caveDragon);
        setField(handler, "dragonBody", caveDragon);
        setField(handler, "dragonStage", caveDragon);
    }

    private static void setSscForm(Player player, String formPath) throws Exception {
        Class<?> componentClass = Class.forName("net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent");
        Object componentKey = componentClass.getField("COMPONENT").get(null);
        Object component = componentKey.getClass().getMethod("get", Object.class).invoke(componentKey, player);
        component.getClass().getMethod("setForm", ResourceLocation.class)
                .invoke(component, ResourceLocation.fromNamespaceAndPath(SSC_NAMESPACE, formPath));
    }
}
