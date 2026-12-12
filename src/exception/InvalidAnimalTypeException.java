package exception;

public class InvalidAnimalTypeException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidAnimalTypeException(String animalType) {
        super("Invalid animal type: " + animalType);
    }
}
