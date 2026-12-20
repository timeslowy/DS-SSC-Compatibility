package by.timeslowly.ds_ssc_compatibility.test;

import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.DragonSpecies;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.DragonBody;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.stage.DragonStage;
import by.timeslowly.ds_ssc_compatibility.compat.DragonSizeAuthority;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleTypes;
import virtuoel.pehkui.util.ScaleUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Runtime checks for the synchronized switch and the actual Pehkui read boundary. The ordinary
 * food test verifies the form fixtures in this same environment.
 */
@GameTestHolder("ds_ssc_compatibility")
@PrefixGameTestTemplate(false)
public final class DragonSizeAuthorityGameTests {
    private static final float TEST_SSC_SCALE = 0.4F;

    private DragonSizeAuthorityGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void pehkuiStoredScaleIsPreservedButNeutralizedOnlyWhileCoexisting(GameTestHelper helper) throws Exception {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // Keep the fixture in a fixed standing pose so the expected DS dimensions are unambiguous.
        player.getAbilities().flying = false;
        player.setPose(Pose.STANDING);
        ScaleData storedScale = ScaleTypes.WIDTH.getScaleData(player);
        storedScale.setScale(TEST_SSC_SCALE);
        ScaleTypes.HEIGHT.getScaleData(player).setScale(TEST_SSC_SCALE);
        ScaleTypes.HITBOX_WIDTH.getScaleData(player).setScale(TEST_SSC_SCALE);
        ScaleTypes.HITBOX_HEIGHT.getScaleData(player).setScale(TEST_SSC_SCALE);
        ScaleTypes.EYE_HEIGHT.getScaleData(player).setScale(TEST_SSC_SCALE);

        helper.assertTrue(!DragonSizeAuthority.isActive(player), "A new player must not start under dragon size authority");
        assertPehkuiValue(helper, player, TEST_SSC_SCALE, "Pehkui's original scale must remain effective outside coexistence");

        setSscForm(player, "ocelot_2");
        helper.assertFalse(DragonSizeAuthority.reconcile(player), "SSC alone must not activate dragon size authority");
        assertPehkuiValue(helper, player, TEST_SSC_SCALE, "SSC-only players must keep their original Pehkui sizing");

        setDragonState(helper, player);
        helper.assertTrue(DragonStateProvider.isDragon(player), "Dragon state fixture did not take effect");
        helper.assertTrue(DragonSizeAuthority.reconcile(player), "Coexistence must activate dragon size authority");
        helper.assertTrue(DragonSizeAuthority.isActive(player), "The synchronized authority flag must be active");
        assertPehkuiValue(helper, player, DragonSizeAuthority.NEUTRAL_SCALE, "Pehkui reads must be neutral while coexisting");
        helper.assertTrue(storedScale.getScale(1.0F) == TEST_SSC_SCALE, "Arbitration must not overwrite Pehkui's stored scale");

        // The event-driven dimensions themselves must be Dragon Survival's baseline, not that
        // baseline multiplied by the SSC hitbox/eye scales that Pehkui still stores above.
        // Measure the real DS-only baseline in this runtime instead of duplicating DS's formula.
        // The control is a dragon-only player with untouched (identity) Pehkui data.
        Player dragonOnly = helper.makeMockPlayer(GameType.SURVIVAL);
        dragonOnly.getAbilities().flying = false;
        dragonOnly.setPose(Pose.STANDING);
        setDragonState(helper, dragonOnly);
        dragonOnly.refreshDimensions();
        var expected = dragonOnly.getDimensions(dragonOnly.getPose());
        var actual = player.getDimensions(player.getPose());
        String diagnostic = " [actual=" + actual.width() + "x" + actual.height() + "/eye=" + actual.eyeHeight()
                + ", DS-only baseline=" + expected.width() + "x" + expected.height() + "/eye=" + expected.eyeHeight() + "]";
        assertNear(helper, actual.width(), expected.width(), "Width under dragon size authority must be Dragon Survival's baseline" + diagnostic);
        assertNear(helper, actual.height(), expected.height(), "Height under dragon size authority must be Dragon Survival's baseline" + diagnostic);
        assertNear(helper, actual.eyeHeight(), expected.eyeHeight(), "Eye height under dragon size authority must be Dragon Survival's baseline" + diagnostic);

        setSscForm(player, "original_before_enable");
        helper.assertTrue(DragonSizeAuthority.reconcile(player), "Leaving the SSC form must end arbitration");
        helper.assertFalse(DragonSizeAuthority.isActive(player), "The authority flag must turn off when coexistence ends");
        assertPehkuiValue(helper, player, TEST_SSC_SCALE, "Pehkui's preserved scale must resume after coexistence ends");
        var restored = player.getDimensions(player.getPose());
        float restoredWidthScale = ScaleUtils.getBoundingBoxWidthScale(player);
        assertNear(helper, restored.width(), expected.width() * restoredWidthScale,
                "After coexistence Pehkui's stored hitbox scales must apply to the still-dragon player again");
        if (!(restored.width() < expected.width() * 0.9F)) {
            helper.fail("After coexistence the player's width must shrink again under Pehkui, got " + restored.width());
        }

        helper.succeed();
    }

    private static void assertPehkuiValue(GameTestHelper helper, Player player, float expected, String message) {
        float actual = ScaleUtils.getTypedScale(player, ScaleTypes.WIDTH, 1.0F);
        if (Math.abs(actual - expected) > 0.0001F) {
            helper.fail(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertNear(GameTestHelper helper, float actual, float expected, String message) {
        if (Math.abs(actual - expected) > 0.001F) {
            helper.fail(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void setDragonState(GameTestHelper helper, Player player) throws Exception {
        var registry = helper.getLevel().registryAccess().registryOrThrow(DragonSpecies.REGISTRY);
        var caveDragon = registry.holders()
                .filter(holder -> holder.key().location().getPath().equals("cave_dragon"))
                .findFirst()
                .orElseThrow();

        var body = helper.getLevel().registryAccess().registryOrThrow(DragonBody.REGISTRY).holders()
                .findFirst()
                .orElseThrow();
        var stage = helper.getLevel().registryAccess().registryOrThrow(DragonStage.REGISTRY).holders()
                .findFirst()
                .orElseThrow();

        DragonStateHandler handler = DragonStateProvider.getData(player);
        setField(handler, "dragonSpecies", caveDragon);
        setField(handler, "dragonBody", body);
        setField(handler, "dragonStage", stage);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void setSscForm(Player player, String formPath) throws Exception {
        Class<?> componentClass = Class.forName("net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent");
        Object componentKey = componentClass.getField("COMPONENT").get(null);
        Object component = componentKey.getClass().getMethod("get", Object.class).invoke(componentKey, player);
        Method setForm = component.getClass().getMethod("setForm", ResourceLocation.class);
        setForm.invoke(component, ResourceLocation.fromNamespaceAndPath("shape-shifter-curse", formPath));
    }
}
