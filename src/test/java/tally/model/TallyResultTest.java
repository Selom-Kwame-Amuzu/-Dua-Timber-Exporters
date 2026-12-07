package tally.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TallyResultTest {

    @Test
    void mergesFileTalliesWithoutLosingData() {
        FileTally first = new FileTally();
        first.totalsByVessel.put("VESSEL_001", 10L);
        first.totalsByVessel.put("VESSEL_002", 20L);
        first.overweightContainers = 1;
        first.warnings.add("warning-1");

        FileTally second = new FileTally();
        second.totalsByVessel.put("VESSEL_002", 5L);
        second.totalsByVessel.put("VESSEL_003", 7L);
        second.overweightContainers = 2;
        second.warnings.add("warning-2");

        TallyResult result = new TallyResult();
        result.add(first);
        result.add(second);

        assertEquals(
                Map.of("VESSEL_001", 10L, "VESSEL_002", 25L, "VESSEL_003", 7L),
                result.totalsByVessel);
        assertEquals(42L, result.grandTotal());
        assertEquals(3L, result.overweightContainers);
        assertEquals(List.of("warning-1", "warning-2"), result.warnings);
    }

    @Test
    void totalsByVesselAreIndependentAcrossResultInstances() {
        FileTally tally = new FileTally();
        tally.totalsByVessel.put("VESSEL_001", 10L);

        TallyResult first = new TallyResult();
        first.add(tally);

        TallyResult second = new TallyResult();
        second.add(tally);

        assertEquals(Map.of("VESSEL_001", 10L), first.totalsByVessel);
        assertEquals(Map.of("VESSEL_001", 10L), second.totalsByVessel);
    }
}
