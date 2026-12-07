package tally.model;

import tally.interfaces.ConsignmentType;

public final class DomesticConsignment implements ConsignmentType {

    @Override
    public String manifestToken() {
        return "DOMESTIC";
    }

    @Override
    public long weightLimitKg() {
        return 28_000;
    }
}
