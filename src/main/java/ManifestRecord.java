/** One parsed manifest line. */
record ManifestRecord(
        String vessel,
        String container,
        ConsignmentType consignmentType,
        long weightKg) {

    boolean isOverweight() {
        return consignmentType.isOverweight(weightKg);
    }

    String overweightWarning() {
        return "Overweight: " + container + " on " + vessel + ", "
                + weightKg + " kg (" + consignmentType.warningLabel() + ")";
    }
}
