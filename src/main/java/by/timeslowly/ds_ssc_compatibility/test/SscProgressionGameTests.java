package by.timeslowly.ds_ssc_compatibility.test;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionGate;
import by.timeslowly.ds_ssc_compatibility.compat.SscProgressionState;
import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runtime checks against the transformed Shape Shifter Curse classes loaded through Connector.
 * The tests mutate the server config only inside try/finally and remove any mock server player
 * they add to the PlayerList, so the remaining GameTest suite sees the stock configuration.
 */
@GameTestHolder("ds_ssc_compatibility")
@PrefixGameTestTemplate(false)
public final class SscProgressionGameTests {
    private static final String SSC_NAMESPACE = "shape-shifter-curse";
    private static final String INSTINCT_UTILS =
            "net.onixary.shapeShifterCurseFabric.player_form.utils.InstinctUtils";
    private static final String PLAYER_FORM_COMPONENT =
            "net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent";
    private static final String CURSED_MOON =
            "net.onixary.shapeShifterCurseFabric.cursed_moon.CursedMoon";

    private SscProgressionGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void gateRequiresSwitchDragonAndEnabledSscForm(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        try {
            setSscForm(player, "bat_0");
            helper.assertFalse(DragonStateProvider.isDragon(player), "SSC fixture must not start as a dragon");

            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(true);
            helper.assertFalse(SscProgressionGate.shouldSuppress(player),
                    "SSC alone must keep its own progression");

            setDragonState(helper, player);
            helper.assertTrue(DragonStateProvider.isDragon(player), "Dragon fixture must take effect");
            helper.assertTrue(SscProgressionGate.shouldSuppress(player),
                    "Dragon plus non-original SSC form must be suppressed");

            setSscForm(player, "original_before_enable");
            helper.assertFalse(SscProgressionGate.shouldSuppress(player),
                    "The pre-enable SSC state must not be gated before the mod is enabled");

            setSscForm(player, "original_shifter");
            helper.assertTrue(SscProgressionGate.shouldSuppress(player),
                    "Original SSC forms must also be gated so a dragon cannot enter the first non-original form");

            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(false);
            helper.assertFalse(SscProgressionGate.shouldSuppress(player),
                    "The default-off switch must leave every player untouched");
        } finally {
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(oldSetting);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void instinctSnapshotFreezesAndThenResumes(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        ServerPlayer player = newUnlistedServerPlayer(helper);
        MinecraftServer server = helper.getLevel().getServer();
        List<ServerPlayer> onlinePlayers = onlinePlayers(server);
        boolean listed = false;
        try {
            helper.getLevel().setDayTime(1000L);
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            Object component = sscComponent(player);
            setField(component, "instinctValue", 50.0F);
            setField(component, "instinctRate", 0.75F);
            Map<?, ?> effects = (Map<?, ?>) getField(component, "instinctEffects");
            effects.clear();

            Class<?> utils = Class.forName(INSTINCT_UTILS);
            Method serverTick = utils.getMethod("serverTick", MinecraftServer.class);
            Method getBaseRate = utils.getMethod("getBaseInstinctRate", Player.class);
            Method addEffect = utils.getMethod("addInstinctEffect", Player.class,
                    ResourceLocation.class, float.class, int.class, boolean.class);
            ResourceLocation sustainedId = id("test_sustained");
            ResourceLocation immediateId = id("test_immediate");

            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(false);
            helper.assertTrue((Float) getBaseRate.invoke(null, player) > 0.0F,
                    "Control form must have a positive base instinct rate");
            seedInstinctEffect(effects, sustainedId);

            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(true);
            helper.assertTrue(SscProgressionGate.shouldSuppress(player), "Fixture must be suppressed");
            helper.assertTrue((Float) getBaseRate.invoke(null, player) == 0.0F,
                    "Base instinct rate must read as zero under suppression");

            onlinePlayers.add(player);
            listed = true;
            serverTick.invoke(null, server);
            assertNear(helper, (Float) getField(component, "instinctValue"), 50.0F,
                    "Instinct value must be frozen");
            assertNear(helper, (Float) getField(component, "instinctRate"), 0.0F,
                    "Displayed instinct rate must become zero");
            helper.assertTrue(effects.containsKey(sustainedId), "Existing sustained effect must be preserved");
            helper.assertTrue(effectDuration(effects.get(sustainedId)) == 3,
                    "Sustained effect remaining duration must not advance while frozen");

            addEffect.invoke(null, player, immediateId, 5.0F, 10, true);
            assertNear(helper, (Float) getField(component, "instinctValue"), 50.0F,
                    "An immediate instinct change must be ignored");
            addEffect.invoke(null, player, immediateId, 1.0F, 10, false);
            helper.assertFalse(effects.containsKey(immediateId),
                    "A newly added sustained instinct effect must be ignored");

            setField(component, "instinctValue", 100.0F);
            serverTick.invoke(null, server);
            assertNear(helper, (Float) getField(component, "instinctValue"), 100.0F,
                    "A value already at the threshold must stay frozen");
            helper.assertTrue(getField(component, "transformTargetForm") == null,
                    "Reaching the instinct threshold must not start a transformation");
            helper.assertTrue(formId(player).toString().equals(SSC_NAMESPACE + ":bat_0"),
                    "The current SSC form must not change at the threshold");

            // Keep the server-tick fixture in the list for the resume check. Replace only the
            // component's sync target with an unregistered mock player: real clients are covered
            // separately, while this keeps the headless test off the login/packet path.
            setField(component, "instinctValue", 50.0F);
            setField(component, "player", helper.makeMockPlayer(GameType.SURVIVAL));
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(false);
            serverTick.invoke(null, server);
            helper.assertTrue((Float) getField(component, "instinctValue") > 50.0F,
                    "Instinct growth must resume after suppression is disabled");
            helper.assertTrue((Float) getField(component, "instinctRate") > 0.0F,
                    "The rate must be recomputed after suppression is disabled");
            helper.assertTrue(effectDuration(effects.get(sustainedId)) == 2,
                    "A preserved sustained effect must resume its countdown");
        } finally {
            if (listed) {
                onlinePlayers.remove(player);
            }
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(oldSetting);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cursedMoonTransformsAreSuppressedAndPendingStateIsCleared(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        ServerPlayer player = newUnlistedServerPlayer(helper);
        try {
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(true);
            Object component = sscComponent(player);
            helper.assertTrue(DragonStateProvider.isDragon(player), "Dragon state fixture must take effect");
            helper.assertTrue(SscProgressionGate.shouldSuppress(player), "Cursed-moon fixture must be suppressed");
            Class<?> moon = Class.forName(CURSED_MOON);
            Method start = moon.getMethod("applyStartCursedMoonEffect", Level.class, Player.class);
            Method end = moon.getMethod("applyEndCursedMoonEffect", Level.class, Player.class);

            start.invoke(null, helper.getLevel(), player);
            helper.assertFalse((Boolean) getField(component, "isCursedMoonApplied"),
                    "Cursed-moon start must not enter the moon-applied state");
            helper.assertTrue(getField(component, "BeforeCursedMoonAppliedForm") == null,
                    "Cursed-moon start must not record a pre-moon form");
            helper.assertTrue(formId(player).toString().equals(SSC_NAMESPACE + ":bat_0"),
                    "Cursed-moon start must not change the current form, got " + formId(player));
            helper.assertTrue(getField(component, "transformTargetForm") == null,
                    "Cursed-moon start must not start a transformation");

            Object currentForm = getField(component, "nowForm");
            setField(component, "isCursedMoonApplied", true);
            setField(component, "BeforeCursedMoonAppliedForm", currentForm);
            setField(component, "AfterCursedMoonAppliedForm", currentForm);
            SscProgressionState.clearPendingCursedMoonState(player);
            helper.assertFalse((Boolean) getField(component, "isCursedMoonApplied"),
                    "Enabling suppression mid-event must clear the pending moon state");
            helper.assertTrue(getField(component, "BeforeCursedMoonAppliedForm") == null,
                    "Pending pre-moon form must be cleared");
            helper.assertTrue(getField(component, "AfterCursedMoonAppliedForm") == null,
                    "Pending post-moon form must be cleared");
            helper.assertTrue(formId(player).toString().equals(SSC_NAMESPACE + ":bat_0"),
                    "Clearing pending moon state must preserve the current form");

            setField(component, "isCursedMoonApplied", true);
            end.invoke(null, helper.getLevel(), player);
            helper.assertTrue((Boolean) getField(component, "isCursedMoonApplied"),
                    "Cursed-moon end must be skipped while suppression is active");
            helper.assertTrue(formId(player).toString().equals(SSC_NAMESPACE + ":bat_0"),
                    "Cursed-moon end must not revert the current form");
            SscProgressionState.clearPendingCursedMoonState(player);
        } finally {
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(oldSetting);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fourEffectiveTransformItemsAreRefusedBeforeUse(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        try {
            setSscForm(player, "bat_0");
            setDragonState(helper, player);
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(true);
            String[] paths = {"catalyst", "powerful_catalyst", "inhibitor", "creative_inhibitor"};
            for (String path : paths) {
                ItemStack stack = sscItem(path);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                InteractionResultHolder<ItemStack> useResult =
                        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(useResult.getResult() == InteractionResult.FAIL,
                        path + " must return a failed use result when suppressed");
                helper.assertTrue(stack.getCount() == 1,
                        path + " must not be consumed by a refused use");

                ItemStack finishResult = stack.copy().finishUsingItem(helper.getLevel(), player);
                helper.assertTrue(finishResult.getItem() == stack.getItem() && finishResult.getCount() == 1,
                        path + " must also be refused if finishUsingItem is reached directly");
            }

            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(false);
            ItemStack allowed = sscItem("catalyst");
            player.setItemInHand(InteractionHand.MAIN_HAND, allowed);
            InteractionResultHolder<ItemStack> allowedResult =
                    allowed.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(allowedResult.getResult().consumesAction(),
                    "A catalyst must still start its normal use when suppression is disabled");
            player.stopUsingItem();
        } finally {
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(oldSetting);
            player.stopUsingItem();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void instinctEffectsStillApplyOutsideSuppression(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        try {
            setSscForm(player, "bat_0");
            Object component = sscComponent(player);
            setField(component, "instinctValue", 10.0F);
            Map<?, ?> effects = (Map<?, ?>) getField(component, "instinctEffects");
            effects.clear();

            Class<?> utils = Class.forName(INSTINCT_UTILS);
            Method addEffect = utils.getMethod("addInstinctEffect", Player.class,
                    ResourceLocation.class, float.class, int.class, boolean.class);
            ResourceLocation immediateId = id("outside_immediate");
            ResourceLocation goldenAppleId = id("outside_golden_apple");

            // Enabled switch, but only SSC is present: this is not coexistence.
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(true);
            addEffect.invoke(null, player, immediateId, 5.0F, 1, true);
            assertNear(helper, (Float) getField(component, "instinctValue"), 15.0F,
                    "SSC-only must keep immediate instinct changes");
            addEffect.invoke(null, player, goldenAppleId, -2.125F, 40, false);
            helper.assertTrue(effects.containsKey(goldenAppleId),
                    "SSC-only must keep the golden-apple instinct reduction effect");

            setDragonState(helper, player);
            helper.assertTrue(SscProgressionGate.shouldSuppress(player), "Coexisting fixture must be suppressed");
            ResourceLocation blockedGoldenId = id("blocked_golden_apple");
            addEffect.invoke(null, player, blockedGoldenId, -2.125F, 40, false);
            helper.assertFalse(effects.containsKey(blockedGoldenId),
                    "Golden-apple-style instinct reduction must be blocked under suppression");
            ResourceLocation blockedImmediateId = id("blocked_immediate");
            addEffect.invoke(null, player, blockedImmediateId, -4.0F, 1, true);
            assertNear(helper, (Float) getField(component, "instinctValue"), 15.0F,
                    "A negative immediate instinct change must be blocked under suppression");
        } finally {
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(oldSetting);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void directTransformHandlersAreGuardedAsDefenceInDepth(GameTestHelper helper) throws Exception {
        boolean oldSetting = CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.get();
        ServerPlayer player = newUnlistedServerPlayer(helper);
        try {
            // bat_2 is eligible for the powerful catalyst / creative inhibitor paths, so these
            // calls would change the form if the handler-level guard were missing.
            setSscForm(player, "bat_2");
            setDragonState(helper, player);
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(true);
            Object component = sscComponent(player);
            Class<?> handlers = Class.forName(
                    "net.onixary.shapeShifterCurseFabric.player_form.utils.TransformRelatedItems");
            String[][] calls = {
                    {"OnUseCatalyst", "catalyst"},
                    {"OnUsePowerfulCatalyst", "powerful_catalyst"},
                    {"OnUseCure", "inhibitor"},
                    {"OnUseCreativeCure", "creative_inhibitor"}
            };
            for (String[] call : calls) {
                Method handler = handlers.getMethod(call[0], Player.class, ItemStack.class);
                handler.invoke(null, player, sscItem(call[1]));
                helper.assertTrue(getField(component, "transformTargetForm") == null,
                        call[0] + " must not schedule a transform while suppressed");
                helper.assertTrue(formId(player).toString().equals(SSC_NAMESPACE + ":bat_2"),
                        call[0] + " must leave the current form unchanged");
            }
        } finally {
            CompatibilityConfig.SUPPRESS_SSC_PROGRESSION.set(oldSetting);
        }
        helper.succeed();
    }

    private static ItemStack sscItem(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(SSC_NAMESPACE, path));
        if (item == net.minecraft.world.item.Items.AIR) {
            throw new IllegalStateException("Missing Shape Shifter Curse item: " + path);
        }
        return new ItemStack(item);
    }

    private static ServerPlayer newUnlistedServerPlayer(GameTestHelper helper) {
        return new ServerPlayer(
                helper.getLevel().getServer(),
                helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "test-mock-player"),
                ClientInformation.createDefault()
        );
    }

    @SuppressWarnings("unchecked")
    private static List<ServerPlayer> onlinePlayers(MinecraftServer server) throws Exception {
        // Used only around a direct InstinctUtils.serverTick call. The player is removed before
        // returning from the test, so no real player tick or login packet path is involved.
        return (List<ServerPlayer>) getField(server.getPlayerList(), "players");
    }

    private static Object newInstinctEffect(ResourceLocation id, float value, int duration) throws Exception {
        Class<?> effectClass = Class.forName(INSTINCT_UTILS + "$InstinctEffect");
        return effectClass.getConstructor(ResourceLocation.class, float.class, int.class)
                .newInstance(id, value, duration);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void seedInstinctEffect(Map effects, ResourceLocation id) throws Exception {
        effects.put(id, newInstinctEffect(id, 0.5F, 3));
    }

    private static void assertNear(GameTestHelper helper, float actual, float expected, String message) {
        if (Math.abs(actual - expected) > 0.0001F) {
            helper.fail(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("ds_ssc_compatibility", path);
    }

    private static void setDragonState(GameTestHelper helper, Player player) throws Exception {
        var registry = helper.getLevel().registryAccess().registryOrThrow(DragonSpecies.REGISTRY);
        Holder<DragonSpecies> caveDragon = registry.holders()
                .filter(holder -> holder.key().location().getPath().equals("cave_dragon"))
                .findFirst()
                .orElseThrow();
        DragonStateHandler handler = DragonStateProvider.getData(player);
        setField(handler, "dragonSpecies", caveDragon);
        setField(handler, "dragonBody", caveDragon);
        setField(handler, "dragonStage", caveDragon);
    }

    private static Object sscComponent(Player player) throws Exception {
        Class<?> componentClass = Class.forName(PLAYER_FORM_COMPONENT);
        Object componentKey = componentClass.getField("COMPONENT").get(null);
        return componentKey.getClass().getMethod("get", Object.class).invoke(componentKey, player);
    }

    private static void setSscForm(Player player, String formPath) throws Exception {
        Object component = sscComponent(player);
        Method setForm = component.getClass().getMethod("setForm", ResourceLocation.class);
        setForm.invoke(component, ResourceLocation.fromNamespaceAndPath(SSC_NAMESPACE, formPath));
    }

    private static ResourceLocation formId(Player player) throws Exception {
        return (ResourceLocation) getField(sscComponent(player), "nowFormID");
    }

    private static int effectDuration(Object effect) throws Exception {
        CompoundTag tag = new CompoundTag();
        effect.getClass().getMethod("toNBT", CompoundTag.class).invoke(effect, tag);
        return tag.getInt("duration");
    }

    private static Object getField(Object target, String name) throws Exception {
        return declaredField(target.getClass(), name).get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        declaredField(target.getClass(), name).set(target, value);
    }

    private static Field declaredField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // A runtime subclass (for example NeoForge's PlayerList) may inherit this field.
            }
        }
        throw new NoSuchFieldException(name + " in " + type.getName());
    }
}
