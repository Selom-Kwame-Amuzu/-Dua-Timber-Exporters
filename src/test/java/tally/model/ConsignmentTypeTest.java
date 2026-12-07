package tally.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import tally.interfaces.ConsignmentType;

class ConsignmentTypeTest {

    @Test
    void allowsExportAtItsLimit() {
        assertFalse(DefaultConsignmentTypes.EXPORT.isOverweight(26_000));
    }

    @Test
    void flagsExportOneKilogramOverItsLimit() {
        assertTrue(DefaultConsignmentTypes.EXPORT.isOverweight(26_001));
    }

    @Test
    void allowsDomesticAtItsLimit() {
        assertFalse(DefaultConsignmentTypes.DOMESTIC.isOverweight(28_000));
    }

    @Test
    void flagsDomesticOneKilogramOverItsLimit() {
        assertTrue(DefaultConsignmentTypes.DOMESTIC.isOverweight(28_001));
    }

    @Test
    void parsesManifestToken() {
        assertSame(DefaultConsignmentTypes.EXPORT,
                DefaultConsignmentTypes.REGISTRY.fromManifestToken("EXPORT"));
    }

    @Test
    void rejectsUnknownManifestToken() {
        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> DefaultConsignmentTypes.REGISTRY.fromManifestToken("UNKNOWN"));

        assertTrue(failure.getMessage().contains("UNKNOWN"));
    }

    @Test
    void describesLimitInWarningLabel() {
        assertEquals("export limit 26000", DefaultConsignmentTypes.EXPORT.warningLabel());
    }

    @Test
    void supportsInjectedRegistryForTestability() {
        ConsignmentType exportOnly = new ExportConsignment();
        ConsignmentTypes registry = new ConsignmentTypes(exportOnly);

        assertSame(exportOnly, registry.fromManifestToken("EXPORT"));
        assertThrows(IllegalArgumentException.class,
                () -> registry.fromManifestToken("DOMESTIC"));
    }
}
