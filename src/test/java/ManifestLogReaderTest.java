import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ManifestLogReaderTest {

    @TempDir
    Path tempDirectory;

    @Test
    void countsReadersOpenedAndClosed() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_001_manifest.log");
        Files.writeString(manifest, "VESSEL_001,DUA001-01,EXPORT,26000\n");
        ManifestLogReader logReader = new ManifestLogReader();

        try (BufferedReader reader = logReader.open(manifest)) {
            assertEquals(
                    "VESSEL_001,DUA001-01,EXPORT,26000", reader.readLine());
        }

        assertEquals(1, logReader.openedCount());
        assertEquals(1, logReader.closedCount());
    }

    @Test
    void countsEachReaderIndependently() throws IOException {
        Path manifest = tempDirectory.resolve("VESSEL_002_manifest.log");
        Files.writeString(manifest, "VESSEL_002,DUA002-01,EXPORT,26000\n");
        ManifestLogReader logReader = new ManifestLogReader();

        try (BufferedReader first = logReader.open(manifest);
                BufferedReader second = logReader.open(manifest)) {
            assertEquals(
                    "VESSEL_002,DUA002-01,EXPORT,26000", first.readLine());
            assertEquals(
                    "VESSEL_002,DUA002-01,EXPORT,26000", second.readLine());
        }

        assertEquals(2, logReader.openedCount());
        assertEquals(2, logReader.closedCount());
    }
}
