package exception;

public class TeamUnavailableException extends RescueException {
    private static final long serialVersionUID = 1L;

    public TeamUnavailableException(String teamId) {
        super("Team " + teamId + " is unavailable or at full capacity");
    }
}
