package exception;

public class InvalidTeamException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidTeamException(String reason) {
        super("Invalid team: " + reason);
    }
}
