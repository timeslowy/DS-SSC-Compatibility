package by.timeslowly.ds_ssc_compatibility.compat;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApoliPowerOwnershipRulesTest {
    private static ResourceLocation id(String value) {
        return ResourceLocation.parse(value);
    }

    @Test
    void sscFormSourceOwnsBothSscAndGenericApoliPowers() {
        assertTrue(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("shape-shifter-curse:form_bat_0_speed"),
                List.of(id("shape-shifter-curse:form_bat_0"))));
        assertTrue(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("apoli:attribute"), List.of(id("shape-shifter-curse:form_bat_0"))));
    }

    @Test
    void accessoryItemSourceAloneDoesNotEnterFirstStageGate() {
        assertFalse(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("shape-shifter-curse:some_ability"), List.of(id("some_addon:ring_of_swiftness"))));
    }

    @Test
    void unrelatedOriginsAndMissingSourcesAreUntouched() {
        assertFalse(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("apoli:attribute"), List.of(id("another_origins:elf"))));
        assertFalse(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("shape-shifter-curse:some_ability"), List.of()));
        assertFalse(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(null, List.of(id("shape-shifter-curse:form_bat_0"))));
    }

    @Test
    void sharedGenericPowerKeepsIndependentGrantButSscDefinedPowerRemainsOwned() {
        assertFalse(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("origins:shared_night_vision"),
                List.of(id("shape-shifter-curse:form_bat_0"), id("another_origins:elf"))));
        assertTrue(ApoliPowerOwnershipRules.belongsToShapeShifterCurse(
                id("shape-shifter-curse:form_bat_0_wing"),
                List.of(id("shape-shifter-curse:form_bat_0"), id("some_addon:ring"))));
    }
}
