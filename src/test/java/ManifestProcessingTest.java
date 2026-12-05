import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ManifestProcessingTest {

    @TempDir
    Path tempDirectory;

    @Test
    void totalsWeightsAndFlagsOverweightContainers() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_001_manifest.log");
        Files.writeString(manifest,
                "VESSEL_001,DUA001-01,EXPORT,26001\n"
                        + "VESSEL_001,DUA001-02,DOMESTIC,28000\n");

        FileTally tally = new BatchTally().processFile(manifest);

        assertEquals(Map.of("VESSEL_001", 54_001L), tally.totalsByVessel);
        assertEquals(1L, tally.overweightContainers);
        assertEquals(List.of(
                "Overweight: DUA001-01 on VESSEL_001, 26001 kg (export limit 26000)"),
                tally.warnings);
    }

    @Test
    void reportsFileAndLineForMalformedRecord() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_002_manifest.log");
        Files.writeString(manifest, "VESSEL_002,DUA002-01,EXPORT,not-a-number\n");

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> new BatchTally().processFile(manifest));

        assertTrue(failure.getMessage().contains(manifest.toString()));
        assertTrue(failure.getMessage().contains("line 1"));
    }

    @Test
    void rejectsRecordWithMissingFields() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_003_manifest.log");
        Files.writeString(manifest, "VESSEL_003,DUA003-01,EXPORT\n");

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> new BatchTally().processFile(manifest));

        assertTrue(failure.getMessage().contains("line 1"));
    }
}
