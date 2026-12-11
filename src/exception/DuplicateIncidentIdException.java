package exception;

public class DuplicateIncidentIdException extends RescueException {
    private static final long serialVersionUID = 1L;

    public DuplicateIncidentIdException(String id) {
        super("Duplicate incident ID: " + id); }
}
