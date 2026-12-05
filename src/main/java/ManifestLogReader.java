import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Opens manifest log files and counts how many readers were opened and closed.
 *
 * <p>The counters are per instance and thread-safe, so one reader can be shared by
 * the worker threads of a single tally run. They exist so the stress harness can
 * show that every reader is closed.
 */
final class ManifestLogReader {

    private final AtomicInteger readersOpened = new AtomicInteger();
    private final AtomicInteger readersClosed = new AtomicInteger();

    BufferedReader open(Path manifest) throws IOException {
        readersOpened.incrementAndGet();
        return new CountingBufferedReader(
                new InputStreamReader(
                        Files.newInputStream(manifest), StandardCharsets.UTF_8),
                readersClosed);
    }

    int openedCount() {
        return readersOpened.get();
    }

    int closedCount() {
        return readersClosed.get();
    }

    private static final class CountingBufferedReader extends BufferedReader {

        private final AtomicInteger readersClosed;

        private CountingBufferedReader(Reader reader, AtomicInteger readersClosed) {
            super(reader);
            this.readersClosed = readersClosed;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                readersClosed.incrementAndGet();
            }
        }
    }
}
