/** Application wiring for supported consignment types. */
final class DefaultConsignmentTypes {

    static final ConsignmentType DOMESTIC = new DomesticConsignment();
    static final ConsignmentType EXPORT = new ExportConsignment();
    static final ConsignmentTypes REGISTRY = new ConsignmentTypes(DOMESTIC, EXPORT);

    private DefaultConsignmentTypes() {
    }
}
