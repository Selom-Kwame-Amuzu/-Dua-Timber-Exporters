package tally.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;

import tally.model.DefaultConsignmentTypes;
import tally.model.ExpectedTally;
import tally.model.TallyResult;
import tally.service.TallyService;

/** Runs the tally repeatedly and compares results against the expected oracle. */
public final class StressHarness {

    public static final int DEFAULT_RUNS = 200;
    public static final int DEFAULT_THREADS = 16;
    private static final int MAX_SHOWN_FAILURES = 10;
    private static final PrintStream OUT = System.out;

    private StressHarness() {
    }

    public static void run(Path dataDirectory, int runs, int threads) throws IOException {
        ExpectedTally expected = ExpectedTally.read(dataDirectory.resolve("EXPECTED.txt"));
        int readersOpened = 0;
        int readersClosed = 0;
        int wrongRuns = 0;
        int runsWithCrashedWorker = 0;
        int shownFailures = 0;

        for (int run = 0; run < runs; run++) {
            TallyService tallyService = new TallyService(DefaultConsignmentTypes.REGISTRY);
            try {
                TallyResult result = tallyService.tally(dataDirectory, threads);
                boolean isWrong = result.grandTotal() != expected.grandTotal()
                        || result.overweightContainers != expected.overweightContainers()
                        || result.warnings.size() != expected.warningCount();
                if (isWrong) {
                    wrongRuns++;
                }
                if (isWrong && shownFailures < MAX_SHOWN_FAILURES) {
                    shownFailures++;
                    OUT.println("run " + run + ": grand " + result.grandTotal()
                            + " (expected " + expected.grandTotal()
                            + "), overweight containers " + result.overweightContainers
                            + " (expected " + expected.overweightContainers()
                            + "), overweight flags " + result.warnings.size()
                            + " (expected " + expected.warningCount() + ")");
                }
            } catch (Exception failure) {
                if (failure instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                runsWithCrashedWorker++;
                wrongRuns++;
                if (shownFailures < MAX_SHOWN_FAILURES) {
                    shownFailures++;
                    String message = failure.getCause() != null
                            ? failure.getCause().toString()
                            : failure.toString();
                    OUT.println("run " + run + ": failed (" + message
                            + "), a worker thread crashed");
                    failure.printStackTrace(OUT);
                }
            } finally {
                readersOpened += tallyService.readersOpened();
                readersClosed += tallyService.readersClosed();
            }
        }

        OUT.println("--- " + runs + " runs on " + threads + " threads: "
                + wrongRuns + " wrong, " + runsWithCrashedWorker
                + " with a crashed worker, " + (runs - wrongRuns) + " correct");
        OUT.println("--- log readers opened: " + readersOpened
                + ", closed: " + readersClosed);
        if (wrongRuns > 0 || runsWithCrashedWorker > 0
                || readersOpened != readersClosed) {
            System.exit(1);
        }
    }
}
