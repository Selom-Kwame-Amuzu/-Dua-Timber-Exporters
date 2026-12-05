import java.util.Locale;

sealed interface ConsignmentType permits DomesticConsignment, ExportConsignment {

    String manifestToken();

    long weightLimitKg();

    default boolean isOverweight(long weightKg) {
        return weightKg > weightLimitKg();
    }

    default String warningLabel() {
        return manifestToken().toLowerCase(Locale.ROOT) + " limit " + weightLimitKg();
    }
}
