package model;

public class Bird extends Animal {
    private final boolean canFly;

    public Bird(boolean canFly) {
        super("Bird");
        this.canFly = canFly;
    }

    public boolean canFly() {
        return canFly;
    }

    @Override
    public int getUrgencyWeight() {
        return canFly ? 2 : 3;          // a bird that cannot fly cannot escape danger
    }
}
