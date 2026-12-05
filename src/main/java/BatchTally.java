import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

// Dua Timber Exporters: daily manifest tally.
// Reads the port's manifest files, one per vessel, totals the weight loaded on each
// vessel, and flags every container over its legal limit before the ship sails.
// Domestic and export consignments have different limits. It works in a quiet week.
// Run "stress" to see the trouble the clerks keep hitting.
public class BatchTally {

    static final int FILES = 150;
    static final int RECORDS_PER_FILE = 60;
    static final Path DATA = Paths.get("data");

    // Results of the last completed tally. Each tally run creates fresh per-task
    // results that are merged only after all tasks complete.
    Map<String, Long> totals = new HashMap<>();
    long overweightContainers = 0;
    List<String> warnings = new ArrayList<>();

    // Counts every log reader opened and closed. The stress mode reports them.
    static final AtomicInteger READERS_OPENED = new AtomicInteger();
    static final AtomicInteger READERS_CLOSED = new AtomicInteger();

    /**
     * Consignment types and their weight rules.
     *
     * <p>Single source of truth for manifest parsing and overweight limits.
     * To add a new type (e.g. TRANSHIPMENT), add one enum constant with its
     * manifest token and weight limit; parsing and overweight checks will apply
     * automatically.
     */
    enum ConsignmentType {
        DOMESTIC(28_000),
        EXPORT(26_000);

        private final long weightLimitKg;

        ConsignmentType(long weightLimitKg) {
            this.weightLimitKg = weightLimitKg;
        }

        long weightLimitKg() {
            return weightLimitKg;
        }

        boolean isOverweight(long weightKg) {
            return weightKg > weightLimitKg;
        }

        String warningLabel() {
            return name().toLowerCase(java.util.Locale.ROOT) + " limit " + weightLimitKg;
        }

        static ConsignmentType fromManifestToken(String token) {
            for (ConsignmentType type : values()) {
                if (type.name().equals(token)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown consignment type: " + token);
        }
    }

    static final class FileTally {
        final Map<String, Long> totalsByVessel = new HashMap<>();
        long overweightContainers = 0;
        final List<String> warnings = new ArrayList<>();
    }

    static final class TallyResult {
        final Map<String, Long> totalsByVessel = new HashMap<>();
        long overweightContainers = 0;
        final List<String> warnings = new ArrayList<>();
        final Set<String> warningSeen = new HashSet<>();

        void add(FileTally fileTally) {
            fileTally.totalsByVessel.forEach((vessel, weight) ->
                    totalsByVessel.merge(vessel, weight, Long::sum));
            overweightContainers += fileTally.overweightContainers;
            for (String warning : fileTally.warnings) {
                if (warningSeen.add(warning)) {
                    warnings.add(warning);
                }
            }
        }

        long grandTotal() {
            long grand = 0;
            for (long value : totalsByVessel.values()) {
                grand += value;
            }
            return grand;
        }
    }

    public static void main(String[] args) throws Exception {
        String cmd = args.length > 0 ? args[0] : "run";
        switch (cmd) {
            case "generate" -> generate();
            case "stress" -> stress(args.length > 1 ? Integer.parseInt(args[1]) : 200,
                                    args.length > 2 ? Integer.parseInt(args[2]) : 16);
            default -> new BatchTally().runOnce();
        }
    }

    // Read one log file and produce a local tally. No shared mutable state is updated.
    static FileTally processFile(Path f) throws IOException {
        FileTally result = new FileTally();
        try (BufferedReader r = openLog(f)) {
            String line;
            int lineNo = 0;
            while ((line = r.readLine()) != null) {
                lineNo++;
                final String key;
                final String id;
                final ConsignmentType consignmentType;
                final long value;
                try {
                    String[] p = line.split(",");
                    key = p[0];
                    id = p[1];
                    consignmentType = ConsignmentType.fromManifestToken(p[2]);
                    value = Long.parseLong(p[3]);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("Malformed manifest record in " + f + " at line " + lineNo + ": " + line, e);
                }

                result.totalsByVessel.merge(key, value, Long::sum);
                if (consignmentType.isOverweight(value)) {
                    result.overweightContainers++;
                    addWarning(result.warnings, "Overweight: " + id + " on " + key + ", " + value
                            + " kg (" + consignmentType.warningLabel() + ")");
                }
            }
        } catch (IOException e) {
            throw new IOException("Could not read manifest " + f + ": " + e.getMessage(), e);
        }
        return result;
    }

    static void addWarning(List<String> warnings, String msg) {
        for (String w : warnings) {
            if (w.equals(msg)) {
                return;
            }
        }
        warnings.add(msg);
    }

    long tally(int threads) throws Exception {
        TallyResult result = new TallyResult();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<FileTally>> futures = new ArrayList<>();
        for (Path f : listData()) {
            final Path file = f;
            futures.add(pool.submit(() -> processFile(file)));
        }
        pool.shutdown();
        if (!pool.awaitTermination(1, TimeUnit.MINUTES)) {
            pool.shutdownNow();
            throw new RuntimeException("Tally timed out after 1 minute");
        }
        for (Future<FileTally> future : futures) {
            result.add(future.get());
        }
        totals = result.totalsByVessel;
        overweightContainers = result.overweightContainers;
        warnings = result.warnings;
        return result.grandTotal();
    }

    void runOnce() throws Exception {
        long grand = tally(8);
        System.out.println(totals.size() + " vessels loaded, " + grand + " kg in total.");
        System.out.println(overweightContainers + " containers over their legal limit, for example:");
        warnings.stream().limit(5).forEach(w -> System.out.println("  " + w));
    }

    static BufferedReader openLog(Path f) throws IOException {
        READERS_OPENED.incrementAndGet();
        return new BufferedReader(new InputStreamReader(Files.newInputStream(f), StandardCharsets.UTF_8)) {
            @Override public void close() throws IOException {
                READERS_CLOSED.incrementAndGet();
                super.close();
            }
        };
    }

    static List<Path> listData() throws IOException {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(DATA, "*.log")) {
            for (Path p : ds) out.add(p);
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    // ---------------------------------------------------------------- generate
    static void generate() throws IOException {
        Files.createDirectories(DATA);
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(DATA, "*.log")) {
            for (Path p : ds) Files.delete(p);
        }
        Random rnd = new Random(42);
        long expectedGrand = 0, expectedScalar = 0;
        Set<String> expectedWarnings = new HashSet<>();
        for (int i = 0; i < FILES; i++) {
            StringBuilder sb = new StringBuilder();
            String vessel = String.format("VESSEL_%03d", i + 1);
            for (int j = 0; j < RECORDS_PER_FILE; j++) {
                String container = String.format("DUA%03d-%02d", i + 1, j + 1);
                ConsignmentType consignmentType = rnd.nextBoolean() ? ConsignmentType.EXPORT : ConsignmentType.DOMESTIC;
                long kg = 16000 + rnd.nextInt(10600);
                sb.append(vessel).append(',').append(container).append(',')
                        .append(consignmentType.name()).append(',').append(kg).append('\n');
                expectedGrand += kg;
                if (consignmentType.isOverweight(kg)) {
                    expectedScalar++;
                    expectedWarnings.add("Overweight: " + container + " on " + vessel + ", " + kg + " kg ("
                            + consignmentType.warningLabel() + ")");
                }
            }
            Files.writeString(DATA.resolve(vessel + "_manifest.log"), sb.toString());
        }
        Files.writeString(DATA.resolve("EXPECTED.txt"),
                expectedGrand + "," + expectedScalar + "," + expectedWarnings.size() + "\n");
        System.out.println("Generated " + FILES + " files. Expected: grand total " + expectedGrand
                + ", overweight containers " + expectedScalar + ", " + expectedWarnings.size() + " overweight flags.");
    }

    // ---------------------------------------------------------------- stress
    static void stress(int runs, int threads) throws Exception {
        String[] e = Files.readString(DATA.resolve("EXPECTED.txt")).trim().split(",");
        long expGrand = Long.parseLong(e[0]), expScalar = Long.parseLong(e[1]);
        int expWarnings = Integer.parseInt(e[2]);
        AtomicInteger crashedWorkers = new AtomicInteger();
        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> crashedWorkers.incrementAndGet());
        READERS_OPENED.set(0);
        READERS_CLOSED.set(0);
        int wrong = 0, crashedRuns = 0, shown = 0;
        for (int i = 0; i < runs; i++) {
            int before = crashedWorkers.get();
            BatchTally job = new BatchTally();
            try {
                long grand = job.tally(threads);
                boolean crashed = crashedWorkers.get() > before;
                boolean bad = grand != expGrand || job.overweightContainers != expScalar || job.warnings.size() != expWarnings;
                if (crashed) crashedRuns++;
                if (bad) wrong++;
                if ((crashed || bad) && shown++ < 10) {
                    System.out.println("run " + i + ": grand " + grand + " (expected " + expGrand + "), overweight containers "
                            + job.overweightContainers + " (expected " + expScalar + "), overweight flags " + job.warnings.size()
                            + " (expected " + expWarnings + ")" + (crashed ? ", a worker thread crashed" : ""));
                }
            } catch (Exception ex) {
                boolean crashed = crashedWorkers.get() > before;
                crashedRuns++;
                wrong++;
                if (shown++ < 10) {
                    String msg = ex.getCause() != null ? ex.getCause().toString() : ex.toString();
                    System.out.println("run " + i + ": failed (" + msg + ")"
                            + (crashed ? ", a worker thread crashed" : ""));
                }
            }
        }
        System.out.println("--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, "
                + crashedRuns + " with a crashed worker, " + (runs - wrong) + " correct");
        System.out.println("--- log readers opened: " + READERS_OPENED.get() + ", closed: " + READERS_CLOSED.get());
        if (wrong > 0 || crashedRuns > 0 || READERS_OPENED.get() != READERS_CLOSED.get()) {
            System.exit(1);
        }
    }
}
