import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;

/** Reads and parses a single manifest log into a local {@link FileTally}. */
final class ManifestReader {

    private final ManifestLogReader logReader;
    private final ConsignmentTypes consignmentTypes;

    ManifestReader(ManifestLogReader logReader, ConsignmentTypes consignmentTypes) {
        this.logReader = logReader;
        this.consignmentTypes = consignmentTypes;
    }

    FileTally read(Path manifest) throws IOException {
        FileTally result = new FileTally();
        try (BufferedReader reader = logReader.open(manifest)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                ManifestRecord record = parseLine(manifest, lineNumber, line);
                result.totalsByVessel.merge(record.vessel(), record.weightKg(), Long::sum);
                if (record.isOverweight()) {
                    result.overweightContainers++;
                    result.warnings.add(record.overweightWarning());
                }
            }
        } catch (IOException e) {
            throw new IOException(
                    "Could not read manifest " + manifest + ": " + e.getMessage(), e);
        }
        return result;
    }

    private ManifestRecord parseLine(Path manifest, int lineNumber, String line) {
        try {
            String[] fields = line.split(",");
            if (fields.length != 4) {
                throw new IllegalArgumentException(
                        "Expected 4 fields but found " + fields.length);
            }
            return new ManifestRecord(
                    fields[0],
                    fields[1],
                    consignmentTypes.fromManifestToken(fields[2]),
                    Long.parseLong(fields[3]));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(
                    "Malformed manifest record in " + manifest + " at line "
                            + lineNumber + ": " + line,
                    e);
        }
    }
}
