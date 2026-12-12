package model;

public class Reptile extends Animal {
    private final boolean venomous;

    public Reptile(boolean venomous) {
        super("Reptile");
        this.venomous = venomous;
    }

    public boolean isVenomous() {
        return venomous;
    }

    @Override
    public int getUrgencyWeight() {
        return venomous ? 4 : 2;        // a venomous reptile is also a danger to people nearby
    }
}
