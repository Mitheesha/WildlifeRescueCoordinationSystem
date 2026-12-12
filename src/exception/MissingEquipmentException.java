package exception;

public class MissingEquipmentException extends RescueException {
    private static final long serialVersionUID = 1L;

    public MissingEquipmentException(String teamId, String equipment) {
        super("Team " + teamId + " does not have the required equipment: " + equipment);
    }
}
