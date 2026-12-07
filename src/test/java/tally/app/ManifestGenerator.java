package tally.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import tally.interfaces.ConsignmentType;
import tally.model.DefaultConsignmentTypes;

/**
 * Test/tooling utility that regenerates sample manifest data and EXPECTED.txt.
 *
 * <p>Not part of production runtime code.
 */
public final class ManifestGenerator {

    private static final int VESSEL_COUNT = 150;
    private static final int CONTAINERS_PER_VESSEL = 60;
    private static final int MIN_CONTAINER_WEIGHT_KG = 16_000;
    private static final int CONTAINER_WEIGHT_RANGE_KG = 10_600;
    private static final long GENERATOR_SEED = 42;

    private ManifestGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path dataDirectory = args.length > 0 ? Path.of(args[0]) : Path.of("data");
        generate(dataDirectory);
    }

    static void generate(Path dataDirectory) throws IOException {
        Files.createDirectories(dataDirectory);
        try (Stream<Path> existing = Files.list(dataDirectory)) {
            List<Path> oldManifests = existing
                    .filter(path -> path.getFileName().toString().endsWith(".log"))
                    .toList();
            for (Path oldManifest : oldManifests) {
                Files.delete(oldManifest);
            }
        }
        Random random = new Random(GENERATOR_SEED);
        long expectedGrandTotal = 0;
        long expectedOverweightContainers = 0;
        Set<String> expectedWarnings = new HashSet<>();
        ConsignmentType[] consignmentTypes = DefaultConsignmentTypes.REGISTRY.values();
        for (int vesselIndex = 0; vesselIndex < VESSEL_COUNT; vesselIndex++) {
            StringBuilder manifestText = new StringBuilder();
            String vessel = String.format("VESSEL_%03d", vesselIndex + 1);
            for (int containerIndex = 0;
                    containerIndex < CONTAINERS_PER_VESSEL;
                    containerIndex++) {
                String container = String.format(
                        "DUA%03d-%02d", vesselIndex + 1, containerIndex + 1);
                ConsignmentType consignmentType =
                        consignmentTypes[random.nextInt(consignmentTypes.length)];
                long weightKg = MIN_CONTAINER_WEIGHT_KG
                        + random.nextInt(CONTAINER_WEIGHT_RANGE_KG);
                manifestText.append(vessel).append(',').append(container).append(',')
                        .append(consignmentType.manifestToken()).append(',')
                        .append(weightKg).append('\n');
                expectedGrandTotal += weightKg;
                if (consignmentType.isOverweight(weightKg)) {
                    expectedOverweightContainers++;
                    expectedWarnings.add("Overweight: " + container + " on " + vessel + ", "
                            + weightKg + " kg (" + consignmentType.warningLabel() + ")");
                }
            }
            Files.writeString(
                    dataDirectory.resolve(vessel + "_manifest.log"),
                    manifestText.toString());
        }
        Files.writeString(dataDirectory.resolve("EXPECTED.txt"),
                expectedGrandTotal + "," + expectedOverweightContainers + ","
                        + expectedWarnings.size() + "\n");
        System.out.println("Generated " + VESSEL_COUNT + " files. Expected: grand total "
                + expectedGrandTotal + ", overweight containers "
                + expectedOverweightContainers + ", " + expectedWarnings.size()
                + " overweight flags.");
    }
}
