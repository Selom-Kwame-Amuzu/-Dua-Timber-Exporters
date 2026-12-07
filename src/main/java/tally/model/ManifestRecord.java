package tally.model;

import tally.interfaces.ConsignmentType;

/** One parsed manifest line. */
public record ManifestRecord(
        String vessel,
        String container,
        ConsignmentType consignmentType,
        long weightKg) {

    public boolean isOverweight() {
        return consignmentType.isOverweight(weightKg);
    }

    public String overweightWarning() {
        return "Overweight: " + container + " on " + vessel + ", "
                + weightKg + " kg (" + consignmentType.warningLabel() + ")";
    }
}
