package exception;

public class InvalidPriorityException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidPriorityException(String reason) {
        super("Invalid priority information: " + reason);
    }
}