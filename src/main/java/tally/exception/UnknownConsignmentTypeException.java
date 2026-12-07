package tally.exception;

public class UnknownConsignmentTypeException extends IllegalArgumentException {

    public UnknownConsignmentTypeException(String token) {
        super("Unknown consignment type: " + token);
    }
}
