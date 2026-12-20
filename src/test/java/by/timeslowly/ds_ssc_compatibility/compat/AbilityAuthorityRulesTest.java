package by.timeslowly.ds_ssc_compatibility.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbilityAuthorityRulesTest {
    @Test
    void defaultAllowsBothSides() {
        assertFalse(AbilityAuthorityRules.shouldSuspend(true, true, true));
    }

    @Test
    void suspensionNeedsDisabledSwitchAndBothForms() {
        assertTrue(AbilityAuthorityRules.shouldSuspend(false, true, true));
        assertFalse(AbilityAuthorityRules.shouldSuspend(false, true, false));
        assertFalse(AbilityAuthorityRules.shouldSuspend(false, false, true));
        assertFalse(AbilityAuthorityRules.shouldSuspend(false, false, false));
    }
}
