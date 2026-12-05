import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Expected oracle values for a tally run. */
record ExpectedTally(long grandTotal, long overweightContainers, int warningCount) {

    static ExpectedTally read(Path path) throws IOException {
        String[] fields = Files.readString(path).trim().split(",");
        if (fields.length != 3) {
            throw new IllegalArgumentException(
                    "Expected 3 fields in " + path + " but found " + fields.length);
        }
        return new ExpectedTally(
                Long.parseLong(fields[0]),
                Long.parseLong(fields[1]),
                Integer.parseInt(fields[2]));
    }
}
