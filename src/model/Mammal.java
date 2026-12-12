package model;

public class Mammal extends Animal {
    private final String size;          // Small, Medium or Large

    public Mammal(String size) {
        super("Mammal");
        if (size == null || !(size.equalsIgnoreCase("Small") || size.equalsIgnoreCase("Medium")
                || size.equalsIgnoreCase("Large"))) {
            throw new IllegalArgumentException("Mammal size must be Small, Medium or Large");
        }
        this.size = size.substring(0, 1).toUpperCase() + size.substring(1).toLowerCase();
    }

    public String getSize() {
        return size;
    }

    @Override
    public int getUrgencyWeight() {
        return size.equals("Large") ? 3 : 2;    // large mammals need more people and equipment
    }
}
