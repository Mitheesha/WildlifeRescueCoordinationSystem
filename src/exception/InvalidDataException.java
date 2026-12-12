package exception;

public class InvalidDataException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidDataException(String reason) {
        super("Invalid data: " + reason);
    }
}
