package tally.exception;

import java.nio.file.Path;

public class InvalidExpectedDataException extends IllegalArgumentException {

    public InvalidExpectedDataException(Path path, int actualFieldCount) {
        super("Expected 3 fields in " + path + " but found " + actualFieldCount);
    }
}
