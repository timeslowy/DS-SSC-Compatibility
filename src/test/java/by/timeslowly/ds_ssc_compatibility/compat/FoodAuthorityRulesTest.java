package by.timeslowly.ds_ssc_compatibility.compat;

import by.timeslowly.ds_ssc_compatibility.config.FoodAuthority;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FoodAuthorityRulesTest {
    @Test
    void unchangedLeavesBothSystemsAloneEvenWhenCoexisting() {
        assertEquals(FoodAuthority.UNCHANGED,
                FoodAuthorityRules.resolve(FoodAuthority.UNCHANGED, true, true));
    }

    @Test
    void configuredAuthorityRequiresBothForms() {
        assertEquals(FoodAuthority.UNCHANGED,
                FoodAuthorityRules.resolve(FoodAuthority.DRAGON_SURVIVAL, false, true));
        assertEquals(FoodAuthority.UNCHANGED,
                FoodAuthorityRules.resolve(FoodAuthority.DRAGON_SURVIVAL, true, false));
        assertEquals(FoodAuthority.UNCHANGED,
                FoodAuthorityRules.resolve(FoodAuthority.SHAPE_SHIFTER_CURSE, false, true));
        assertEquals(FoodAuthority.UNCHANGED,
                FoodAuthorityRules.resolve(FoodAuthority.SHAPE_SHIFTER_CURSE, true, false));
    }

    @Test
    void chosenAuthorityWinsWhenBothFormsArePresent() {
        assertEquals(FoodAuthority.DRAGON_SURVIVAL,
                FoodAuthorityRules.resolve(FoodAuthority.DRAGON_SURVIVAL, true, true));
        assertEquals(FoodAuthority.SHAPE_SHIFTER_CURSE,
                FoodAuthorityRules.resolve(FoodAuthority.SHAPE_SHIFTER_CURSE, true, true));
    }

    @Test
    void nullConfigurationIsSafe() {
        assertEquals(FoodAuthority.UNCHANGED, FoodAuthorityRules.resolve(null, true, true));
    }
}
