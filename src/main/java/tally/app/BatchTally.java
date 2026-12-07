package tally.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

import tally.exception.InvalidCommandArgumentException;

// Dua Timber Exporters: daily manifest tally CLI entrypoint.
public final class BatchTally {

    private static final Path DATA_DIRECTORY = Path.of("data");

    private BatchTally() {
    }

    public static void main(String[] args)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        String command = args.length > 0 ? args[0] : "run";
        try {
            switch (command) {
                case "run" -> new TallyApplication().runOnce();
                case "stress" -> StressHarness.run(
                        DATA_DIRECTORY,
                        intArgument(args, 1, StressHarness.DEFAULT_RUNS, "runs"),
                        intArgument(args, 2, StressHarness.DEFAULT_THREADS, "threads"));
                default -> throw new InvalidCommandArgumentException(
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
                throw new InvalidCommandArgumentException(
                        name + " must be at least 1, but was: " + value);
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidCommandArgumentException(
                    name + " must be a whole number, but was: " + args[index], e);
        }
    }
}
