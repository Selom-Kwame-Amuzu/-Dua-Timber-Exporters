package tally.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

import tally.model.DefaultConsignmentTypes;
import tally.model.FileTally;
import tally.model.TallyResult;
import tally.service.TallyService;

/** Application facade for running manifest tallies and printing the summary report. */
public final class TallyApplication {

    private static final Path DATA_DIRECTORY = Path.of("data");
    private static final int DEFAULT_TALLY_THREADS = 8;
    private static final int SAMPLE_WARNING_COUNT = 5;

    private final TallyService tallyService;

    public TallyApplication() {
        this(new TallyService(DefaultConsignmentTypes.REGISTRY));
    }

    public TallyApplication(TallyService tallyService) {
        this.tallyService = tallyService;
    }

    public FileTally processFile(Path manifest) throws IOException {
        return tallyService.processFile(manifest);
    }

    public TallyResult tally(int threads)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        return tallyService.tally(DATA_DIRECTORY, threads);
    }

    public void runOnce()
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        TallyResult result = tally(DEFAULT_TALLY_THREADS);
        System.out.println(result.totalsByVessel.size() + " vessels loaded, "
                + result.grandTotal() + " kg in total.");
        System.out.println(result.overweightContainers
                + " containers over their legal limit, for example:");
        result.warnings.stream().limit(SAMPLE_WARNING_COUNT)
                .forEach(warning -> System.out.println("  " + warning));
    }

    public int readersOpened() {
        return tallyService.readersOpened();
    }

    public int readersClosed() {
        return tallyService.readersClosed();
    }
}
