package tally.exception;

public class InvalidCommandArgumentException extends IllegalArgumentException {

    public InvalidCommandArgumentException(String message) {
        super(message);
    }

    public InvalidCommandArgumentException(String message, Throwable cause) {
        super(message, cause);
    }
}
