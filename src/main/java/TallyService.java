import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

/** Coordinates concurrent manifest processing and merges per-file tallies. */
final class TallyService {

    private static final int TALLY_TIMEOUT_MINUTES = 1;

    private final ManifestLogReader logReader = new ManifestLogReader();
    private final ManifestReader manifestReader;

    TallyService(ConsignmentTypes consignmentTypes) {
        this.manifestReader = new ManifestReader(logReader, consignmentTypes);
    }

    FileTally processFile(Path manifest) throws IOException {
        return manifestReader.read(manifest);
    }

    TallyResult tally(Path dataDirectory, int threads)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        TallyResult result = new TallyResult();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<FileTally>> futures = listManifests(dataDirectory).stream()
                    .map(manifest -> pool.submit(() -> processFile(manifest)))
                    .toList();
            pool.shutdown();
            if (!pool.awaitTermination(TALLY_TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                throw new TimeoutException(
                        "Tally timed out after " + TALLY_TIMEOUT_MINUTES + " minute(s)");
            }
            for (Future<FileTally> future : futures) {
                result.add(future.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        } finally {
            pool.shutdownNow();
        }
        return result;
    }

    static List<Path> listManifests(Path dataDirectory) throws IOException {
        try (Stream<Path> paths = Files.list(dataDirectory)) {
            return paths
                    .filter(path -> path.getFileName().toString().endsWith(".log"))
                    .sorted(Comparator.comparing((Path path) -> path.getFileName().toString()))
                    .toList();
        }
    }

    int readersOpened() {
        return logReader.openedCount();
    }

    int readersClosed() {
        return logReader.closedCount();
    }
}
