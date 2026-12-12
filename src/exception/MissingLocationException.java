package exception;

public class MissingLocationException extends RescueException {
    private static final long serialVersionUID = 1L;

    public MissingLocationException() {
        super("A location is required");
    }
}
