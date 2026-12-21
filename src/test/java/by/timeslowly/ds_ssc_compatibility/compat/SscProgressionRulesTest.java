package by.timeslowly.ds_ssc_compatibility.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SscProgressionRulesTest {
    @Test
    void disabledSwitchNeverSuppresses() {
        assertFalse(SscProgressionRules.shouldSuppress(false, true, true));
        assertFalse(SscProgressionRules.shouldSuppress(false, true, false));
        assertFalse(SscProgressionRules.shouldSuppress(false, false, true));
    }

    @Test
    void suppressionRequiresDragonAndEnabledSscForm() {
        assertTrue(SscProgressionRules.shouldSuppress(true, true, true));
        assertFalse(SscProgressionRules.shouldSuppress(true, true, false));
        assertFalse(SscProgressionRules.shouldSuppress(true, false, true));
        assertFalse(SscProgressionRules.shouldSuppress(true, false, false));
    }
}
