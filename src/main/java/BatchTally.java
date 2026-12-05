import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

// Dua Timber Exporters: daily manifest tally.
// Reads the port's manifest files, one per vessel, totals the weight loaded on each
// vessel, and flags every container over its legal limit before the ship sails.
// Domestic and export consignments have different limits.
public class BatchTally {

    private static final Path DATA_DIRECTORY = Path.of("data");
    private static final int DEFAULT_TALLY_THREADS = 8;
    private static final int SAMPLE_WARNING_COUNT = 5;

    private final TallyService tallyService = new TallyService(DefaultConsignmentTypes.REGISTRY);

    public static void main(String[] args)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        String command = args.length > 0 ? args[0] : "run";
        try {
            switch (command) {
                case "run" -> new BatchTally().runOnce();
                case "stress" -> StressHarness.run(
                        DATA_DIRECTORY,
                        intArgument(args, 1, StressHarness.DEFAULT_RUNS, "runs"),
                        intArgument(args, 2, StressHarness.DEFAULT_THREADS, "threads"));
                default -> throw new IllegalArgumentException(
                        "Unknown command: " + command + ". Use run or stress.");
            }
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        }
    }

    private static int intArgument(
            String[] args, int index, int defaultValue, String name) {
        if (args.length <= index) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(args[index]);
            if (value < 1) {
                throw new IllegalArgumentException(
                        name + " must be at least 1, but was: " + value);
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    name + " must be a whole number, but was: " + args[index], e);
        }
    }

    FileTally processFile(Path manifest) throws IOException {
        return tallyService.processFile(manifest);
    }

    TallyResult tally(int threads)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        return tallyService.tally(DATA_DIRECTORY, threads);
    }

    void runOnce()
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        TallyResult result = tally(DEFAULT_TALLY_THREADS);
        System.out.println(result.totalsByVessel.size() + " vessels loaded, "
                + result.grandTotal() + " kg in total.");
        System.out.println(result.overweightContainers
                + " containers over their legal limit, for example:");
        result.warnings.stream().limit(SAMPLE_WARNING_COUNT)
                .forEach(warning -> System.out.println("  " + warning));
    }

    int readersOpened() {
        return tallyService.readersOpened();
    }

    int readersClosed() {
        return tallyService.readersClosed();
    }
}
