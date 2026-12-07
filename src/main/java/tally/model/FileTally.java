package tally.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FileTally {
    public final Map<String, Long> totalsByVessel = new HashMap<>();
    public long overweightContainers;
    public final List<String> warnings = new ArrayList<>();
}
