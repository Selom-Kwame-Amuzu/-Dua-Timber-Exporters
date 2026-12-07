package tally.model;

import java.util.List;
import java.util.Objects;

import tally.exception.UnknownConsignmentTypeException;
import tally.interfaces.ConsignmentType;

/** Registry and lookup for supported consignment types. */
public final class ConsignmentTypes {

    private final List<ConsignmentType> values;

    public ConsignmentTypes(ConsignmentType... values) {
        this.values = List.of(Objects.requireNonNull(values, "values"));
        if (this.values.isEmpty()) {
            throw new IllegalArgumentException("values must not be empty");
        }
    }

    public ConsignmentType fromManifestToken(String token) {
        return values.stream()
                .filter(type -> type.manifestToken().equals(token))
                .findFirst()
                .orElseThrow(() -> new UnknownConsignmentTypeException(token));
    }

    public ConsignmentType[] values() {
        return values.toArray(ConsignmentType[]::new);
    }
}
