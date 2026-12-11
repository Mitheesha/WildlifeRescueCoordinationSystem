package exception;

public class TeamUnavailableException extends RescueException {
    private static final long serialVersionUID = 1L;

    public TeamUnavailableException(String teamId) { super("Team is unavailable or has reached capacity: " + teamId); }
}
