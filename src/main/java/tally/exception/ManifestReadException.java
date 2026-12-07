package tally.exception;

import java.io.IOException;
import java.nio.file.Path;

public class ManifestReadException extends IOException {

    public ManifestReadException(Path manifest, Throwable cause) {
        super("Could not read manifest " + manifest + ": " + cause, cause);
    }
}
