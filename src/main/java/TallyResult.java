import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Aggregated tally result for a completed run. */
final class TallyResult {
    final Map<String, Long> totalsByVessel = new HashMap<>();
    long overweightContainers = 0;
    final Set<String> warnings = new LinkedHashSet<>();

    void add(FileTally fileTally) {
        fileTally.totalsByVessel.forEach((vessel, weight) ->
                totalsByVessel.merge(vessel, weight, Long::sum));
        overweightContainers += fileTally.overweightContainers;
        warnings.addAll(fileTally.warnings);
    }

    long grandTotal() {
        return totalsByVessel.values().stream()
                .mapToLong(Long::longValue)
                .sum();
    }
}
