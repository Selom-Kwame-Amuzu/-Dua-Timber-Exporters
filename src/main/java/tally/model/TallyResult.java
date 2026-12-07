package tally.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TallyResult {
    public final Map<String, Long> totalsByVessel = new HashMap<>();
    public long overweightContainers;
    public final List<String> warnings = new ArrayList<>();

    public void add(FileTally tally) {
        tally.totalsByVessel.forEach((vessel, kilograms) ->
                totalsByVessel.merge(vessel, kilograms, Math::addExact));
        overweightContainers += tally.overweightContainers;
        warnings.addAll(tally.warnings);
    }

    public long grandTotal() {
        return totalsByVessel.values().stream()
                .mapToLong(Long::longValue)
                .reduce(0L, Math::addExact);
    }
}
