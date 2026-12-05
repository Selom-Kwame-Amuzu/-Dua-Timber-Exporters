import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Local tally result for a single manifest file. */
final class FileTally {
    final Map<String, Long> totalsByVessel = new HashMap<>();
    long overweightContainers = 0;
    final List<String> warnings = new ArrayList<>();
}
