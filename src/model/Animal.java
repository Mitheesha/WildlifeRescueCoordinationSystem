package model;

public abstract class Animal {
    private final String animalType;

    protected Animal(String animalType) {
        this.animalType = animalType;
    }

    public String getAnimalType() {
        return animalType;
    }

    public abstract int getUrgencyWeight();
}
