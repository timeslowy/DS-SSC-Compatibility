package by.timeslowly.ds_ssc_compatibility.test;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.handlers.DragonFoodHandler;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.timeslowly.ds_ssc_compatibility.compat.FoodAuthorityGate;
import by.timeslowly.ds_ssc_compatibility.compat.SscFormState;
import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import by.timeslowly.ds_ssc_compatibility.config.FoodAuthority;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

@GameTestHolder("ds_ssc_compatibility")
@PrefixGameTestTemplate(false)
public final class FoodAuthorityGameTests {
    private static final String SSC_NAMESPACE = "shape-shifter-curse";

    private FoodAuthorityGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void authoritativeRoutingForCoexistingForms(GameTestHelper helper) throws Exception {
        FoodAuthority oldAuthority = CompatibilityConfig.FOOD_AUTHORITY.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        try {
            // Default state: neither form, so even a configured authority must leave everything alone.
            CompatibilityConfig.FOOD_AUTHORITY.set(FoodAuthority.DRAGON_SURVIVAL);
            helper.assertTrue(FoodAuthorityGate.currentAuthority(player) == FoodAuthority.UNCHANGED,
                    "No form state must mean no arbitration");

            setSscForm(player, "bat_0");
            helper.assertTrue(SscFormState.isNonOriginalForm(player), "bat_0 must count as a non-original SSC form");
            helper.assertFalse(DragonStateProvider.isDragon(player), "Mock player must not start as a dragon");
            helper.assertTrue(FoodAuthorityGate.currentAuthority(player) == FoodAuthority.UNCHANGED,
                    "SSC form without dragon state must mean no arbitration");

            setDragonState(helper, player);
            helper.assertTrue(DragonStateProvider.isDragon(player), "Dragon state setup failed");
            helper.assertTrue(FoodAuthorityGate.currentAuthority(player) == FoodAuthority.DRAGON_SURVIVAL,
                    "Dragon + non-original SSC form must use configured authority");

            ItemStack coal = new ItemStack(Items.COAL);
            ItemStack bread = new ItemStack(Items.BREAD);

            // With no arbitration, DS turns coal into cave-dragon food and bread into bad food, while the SSC-side
            // hooks stay available. This is the historical behavior.
            CompatibilityConfig.FOOD_AUTHORITY.set(FoodAuthority.UNCHANGED);
            assertTrue(helper, coal.getFoodProperties(player) != null && coal.getFoodProperties(player).nutrition() == 1,
                    "DS should make coal edible while arbitration is unchanged");
            assertTrue(helper, bread.getFoodProperties(player) != null && bread.getFoodProperties(player).nutrition() == 1,
                    "DS should turn ordinary bread into bad food while arbitration is unchanged");
            assertTrue(helper, readSscCustomFood(player) != null, "SSC custom food must be available while unchanged");
            assertTrue(helper, apoliModifyFoodApplies(player, bread), "Apoli modify_food must apply while unchanged");

            // Shape Shifter Curse wins: Dragon Survival's food lookup and duration contribution disappear, while SSC's
            // own food paths remain available.
            CompatibilityConfig.FOOD_AUTHORITY.set(FoodAuthority.SHAPE_SHIFTER_CURSE);
            helper.assertTrue(FoodAuthorityGate.blocksDragonSurvivalFood(player), "SSC authority must block DS food");
            assertTrue(helper, coal.getFoodProperties(player) == null,
                    "Coal must not become food without the DS diet");
            FoodProperties vanillaBread = bread.getFoodProperties(player);
            assertTrue(helper, vanillaBread != null && vanillaBread.nutrition() == 5,
                    "Bread must use its vanilla food value under SSC authority");
            helper.assertTrue(DragonFoodHandler.getUseDuration(coal, player, coal.getUseDuration(player)) == 0,
                    "DS coal eating duration must be suppressed under SSC authority");
            assertTrue(helper, readSscCustomFood(player) != null, "SSC custom food must survive SSC authority");
            assertTrue(helper, apoliModifyFoodApplies(player, bread), "Apoli modify_food must survive SSC authority");

            // Dragon Survival wins: its diet remains, and both SSC-side food mechanisms are suppressed.
            CompatibilityConfig.FOOD_AUTHORITY.set(FoodAuthority.DRAGON_SURVIVAL);
            helper.assertTrue(FoodAuthorityGate.blocksShapeShifterCurseFood(player), "DS authority must block SSC food");
            assertTrue(helper, coal.getFoodProperties(player) != null && coal.getFoodProperties(player).nutrition() == 1,
                    "Coal must still be DS food under DS authority");
            helper.assertTrue(DragonFoodHandler.getUseDuration(coal, player, coal.getUseDuration(player)) == 16,
                    "DS eating duration must remain under DS authority");
            assertTrue(helper, readSscCustomFood(player) == null, "SSC custom food must be suppressed under DS authority");
            helper.assertFalse(apoliModifyFoodApplies(player, bread), "Apoli modify_food must be suppressed under DS authority");

            // Original SSC forms do not satisfy coexistence, even if DS still considers the player a dragon.
            setSscForm(player, "original_shifter");
            helper.assertFalse(SscFormState.isNonOriginalForm(player), "original_shifter must be an original form");
            helper.assertTrue(FoodAuthorityGate.currentAuthority(player) == FoodAuthority.UNCHANGED,
                    "Original SSC form must bypass arbitration");
            assertTrue(helper, coal.getFoodProperties(player) != null && coal.getFoodProperties(player).nutrition() == 1,
                    "DS food must be restored for an original SSC form");
            assertTrue(helper, readSscCustomFood(player) != null, "SSC custom food must be restored for an original SSC form");
        } finally {
            CompatibilityConfig.FOOD_AUTHORITY.set(oldAuthority);
        }

        helper.succeed();
    }

    private static void assertTrue(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static void setDragonState(GameTestHelper helper, Player player) throws Exception {
        var registry = helper.getLevel().registryAccess().registryOrThrow(DragonSpecies.REGISTRY);
        Holder<DragonSpecies> caveDragon = registry.holders()
                .filter(holder -> holder.key().location().getPath().equals("cave_dragon"))
                .findFirst()
                .orElseThrow();

        // The full transform path sends packets and updates attributes, which a GameTest mock player cannot do.
        // isDragon() itself only checks that these three state slots exist, and our food gate reads the species.
        DragonStateHandler handler = DragonStateProvider.getData(player);
        setField(handler, "dragonSpecies", caveDragon);
        setField(handler, "dragonBody", caveDragon);
        setField(handler, "dragonStage", caveDragon);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void setSscForm(Player player, String formPath) throws Exception {
        Class<?> componentClass = Class.forName("net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent");
        Field componentKeyField = componentClass.getField("COMPONENT");
        Object componentKey = componentKeyField.get(null);
        Method getComponent = componentKey.getClass().getMethod("get", Object.class);
        Object component = getComponent.invoke(componentKey, player);
        Method setForm = component.getClass().getMethod("setForm", ResourceLocation.class);
        setForm.invoke(component, ResourceLocation.fromNamespaceAndPath(SSC_NAMESPACE, formPath));
    }

    private static void seedSscCustomFood(Player player) throws Exception {
        Class<?> utils = Class.forName("net.onixary.shapeShifterCurseFabric.util.CustomEdibleUtils");
        Method addCustomEdible = utils.getMethod(
                "addCustomEdible", Player.class, ResourceLocation.class, FoodProperties.class
        );
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(Items.AMETHYST_SHARD);
        FoodProperties custom = new FoodProperties.Builder().nutrition(10).saturationModifier(0.3F).alwaysEdible().build();
        addCustomEdible.invoke(null, player, itemId, custom);
    }

    private static FoodProperties readSscCustomFood(Player player) throws Exception {
        seedSscCustomFood(player);
        Class<?> utils = Class.forName("net.onixary.shapeShifterCurseFabric.util.CustomEdibleUtils");
        Method getPowerFood = utils.getMethod("getPowerFoodComponent", Player.class, ItemStack.class);
        return (FoodProperties) getPowerFood.invoke(null, player, new ItemStack(Items.AMETHYST_SHARD));
    }

    private static boolean apoliModifyFoodApplies(Player player, ItemStack stack) throws Exception {
        Class<?> powerClass = Class.forName("io.github.apace100.apoli.power.ModifyFoodPower");
        Constructor<?> target = null;
        for (Constructor<?> constructor : powerClass.getConstructors()) {
            if (constructor.getParameterCount() == 12) {
                target = constructor;
                break;
            }
        }
        if (target == null) {
            throw new IllegalStateException("ModifyFoodPower constructor not found");
        }

        // Only the entity is consulted by doesApply for this fixture; all optional power data can be absent.
        Object power = target.newInstance(null, player, null, null, null, null, null, null, null, null, false, false);
        Method doesApply = powerClass.getMethod("doesApply", ItemStack.class);
        return (Boolean) doesApply.invoke(power, stack);
    }
}
