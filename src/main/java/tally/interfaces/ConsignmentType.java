package tally.interfaces;

import java.util.Locale;

/**
 * Consignment weight-rule contract.
 *
 * <p>To add a new type (e.g. TRANSHIPMENT), add one concrete class and register it in
 * {@link tally.model.DefaultConsignmentTypes}.
 */
public interface ConsignmentType {

    String manifestToken();

    long weightLimitKg();

    default boolean isOverweight(long weightKg) {
        return weightKg > weightLimitKg();
    }

    default String warningLabel() {
        return manifestToken().toLowerCase(Locale.ROOT) + " limit " + weightLimitKg();
    }
}
