import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TallyResultTest {

    @Test
    void mergesVesselTotalsAndCounts() {
        TallyResult result = new TallyResult();

        result.add(fileTally("VESSEL_001", 100L, 1L, "first warning"));
        result.add(fileTally("VESSEL_002", 200L, 2L, "second warning"));

        assertEquals(300L, result.grandTotal());
        assertEquals(3L, result.overweightContainers);
        assertEquals(2, result.warnings.size());
        assertEquals(200L, result.totalsByVessel.get("VESSEL_002"));
    }

    @Test
    void ignoresDuplicateWarnings() {
        TallyResult result = new TallyResult();

        result.add(fileTally("VESSEL_001", 100L, 1L, "duplicate"));
        result.add(fileTally("VESSEL_001", 100L, 1L, "duplicate"));

        assertEquals(1, result.warnings.size());
    }

    private static FileTally fileTally(
            String vessel, long weightKg, long overweightContainers, String warning) {
        FileTally tally = new FileTally();
        tally.totalsByVessel.put(vessel, weightKg);
        tally.overweightContainers = overweightContainers;
        tally.warnings.add(warning);
        return tally;
    }
}
