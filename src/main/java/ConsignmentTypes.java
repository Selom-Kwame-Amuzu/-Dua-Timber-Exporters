import java.util.List;
import java.util.Objects;

/** Registry and lookup for supported consignment types. */
final class ConsignmentTypes {

    private final List<ConsignmentType> values;

    ConsignmentTypes(ConsignmentType... values) {
        this.values = List.of(Objects.requireNonNull(values, "values"));
        if (this.values.isEmpty()) {
            throw new IllegalArgumentException("values must not be empty");
        }
    }

    ConsignmentType fromManifestToken(String token) {
        return values.stream()
                .filter(type -> type.manifestToken().equals(token))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown consignment type: " + token));
    }

    ConsignmentType[] values() {
        return values.toArray(ConsignmentType[]::new);
    }
}
