package tally.model;

import tally.interfaces.ConsignmentType;

/** Application wiring for supported consignment types. */
public final class DefaultConsignmentTypes {

    public static final ConsignmentType DOMESTIC = new DomesticConsignment();
    public static final ConsignmentType EXPORT = new ExportConsignment();
    public static final ConsignmentTypes REGISTRY = new ConsignmentTypes(DOMESTIC, EXPORT);

    private DefaultConsignmentTypes() {
    }
}
