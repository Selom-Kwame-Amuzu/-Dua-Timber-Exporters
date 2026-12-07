package tally.io;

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

import tally.app.TallyApplication;
import tally.model.FileTally;

class ManifestProcessingTest {

    @TempDir
    Path tempDirectory;

    @Test
    void totalsWeightsAndFlagsOverweightContainers() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_001_manifest.log");
        Files.writeString(manifest,
                "VESSEL_001,DUA001-01,EXPORT,26001\n"
                        + "VESSEL_001,DUA001-02,DOMESTIC,28000\n");

        FileTally tally = new TallyApplication().processFile(manifest);

        assertEquals(Map.of("VESSEL_001", 54_001L), tally.totalsByVessel);
        assertEquals(1L, tally.overweightContainers);
        assertEquals(List.of(
                "Overweight: DUA001-01 on VESSEL_001, 26001 kg (export limit 26000)"),
                tally.warnings);
    }

    @Test
    void reportsFileAndLineForMalformedRecord() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_009_manifest.log");
        Files.writeString(manifest,
                "VESSEL_009,DUA009-01,EXPORT,26000\n"
                        + "VESSEL_009,DUA009-02,DOMESTIC,not-a-number\n");

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> new TallyApplication().processFile(manifest));

        assertTrue(failure.getMessage().contains("VESSEL_009_manifest.log"));
        assertTrue(failure.getMessage().contains("line 2"));
        assertTrue(failure.getMessage().contains("not-a-number"));
    }

    @Test
    void reportsUnknownConsignmentType() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_010_manifest.log");
        Files.writeString(manifest, "VESSEL_010,DUA010-01,REEFER,1000\n");

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> new TallyApplication().processFile(manifest));

        assertTrue(failure.getMessage().contains("REEFER"));
    }
}
