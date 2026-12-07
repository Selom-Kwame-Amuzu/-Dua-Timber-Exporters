package tally.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import tally.exception.InvalidExpectedDataException;

/** Expected oracle values for a tally run. */
public record ExpectedTally(long grandTotal, long overweightContainers, int warningCount) {

    public static ExpectedTally read(Path path) throws IOException {
        String[] fields = Files.readString(path).trim().split(",");
        if (fields.length != 3) {
            throw new InvalidExpectedDataException(path, fields.length);
        }
        return new ExpectedTally(
                Long.parseLong(fields[0]),
                Long.parseLong(fields[1]),
                Integer.parseInt(fields[2]));
    }
}
