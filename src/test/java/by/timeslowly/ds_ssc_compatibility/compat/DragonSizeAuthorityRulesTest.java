package by.timeslowly.ds_ssc_compatibility.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DragonSizeAuthorityRulesTest {
    @Test
    void arbitrationStartsOnlyWhenBothFormsArePresent() {
        assertTrue(DragonSizeAuthorityRules.shouldArbitrate(true, true));
        assertFalse(DragonSizeAuthorityRules.shouldArbitrate(true, false));
        assertFalse(DragonSizeAuthorityRules.shouldArbitrate(false, true));
        assertFalse(DragonSizeAuthorityRules.shouldArbitrate(false, false));
    }
}
