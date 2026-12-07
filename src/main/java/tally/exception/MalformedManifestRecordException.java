package tally.exception;

import java.nio.file.Path;

public class MalformedManifestRecordException extends IllegalArgumentException {

    public MalformedManifestRecordException(Path manifest, int lineNumber, String line, Throwable cause) {
        super("Malformed manifest record in " + manifest + " at line " + lineNumber + ": " + line, cause);
    }
}
