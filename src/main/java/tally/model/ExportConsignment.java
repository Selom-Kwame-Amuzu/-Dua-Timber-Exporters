package tally.model;

import tally.interfaces.ConsignmentType;

public final class ExportConsignment implements ConsignmentType {

    @Override
    public String manifestToken() {
        return "EXPORT";
    }

    @Override
    public long weightLimitKg() {
        return 26_000;
    }
}
