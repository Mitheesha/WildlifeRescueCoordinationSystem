import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import exception.InvalidPriorityException;
import model.Animal;
import model.Bird;
import model.Mammal;
import model.Reptile;
import model.RescueIncident;
import people.Reporter;
import service.PriorityCalculator;


class PriorityCalculatorTest {
    private final PriorityCalculator calculator = new PriorityCalculator();
    private final Reporter reporter = new Reporter("Test", "0771234567", null);

    @Test
    void injuredBirdOnHighwayInDangerIsCritical() throws Exception {
        RescueIncident incident = new RescueIncident(reporter, "injured", "Highway A1", true);
        incident.addAnimal(new Bird(false));
        int score = calculator.calculatePriority(incident);
        assertEquals(78, score);         // 30 condition + 30 danger + 3 bird + 15 road
        assertEquals("Critical", calculator.categorise(score));
    }

    @Test
    void displacedBirdInGardenIsLow() throws Exception {
        RescueIncident incident = new RescueIncident(reporter, "displaced", "Garden", false);
        incident.addAnimal(new Bird(true));
        int score = calculator.calculatePriority(incident);
        assertEquals(12, score);                        // 10 condition + 2 bird
        assertEquals("Low", calculator.categorise(score));
    }

    @Test
    void categoryBoundaries() {
        assertEquals("Critical", calculator.categorise(70));
        assertEquals("High", calculator.categorise(69));
        assertEquals("High", calculator.categorise(50));
        assertEquals("Medium", calculator.categorise(49));
        assertEquals("Medium", calculator.categorise(30));
        assertEquals("Low", calculator.categorise(29));
    }

    @Test
    void animalPointsAreCappedAt20() throws Exception {
        RescueIncident incident = new RescueIncident(reporter, "trapped", "Garden", false);
        for (int i = 0; i < 10; i++) {
            incident.addAnimal(new Reptile(true));              // 10 x 4 = 40 points before the cap
        }
        assertEquals(45, calculator.calculatePriority(incident));   // 25 condition + 20 (capped)
    }

    @Test
    void eachAnimalTypeWorksOutItsOwnUrgencyWeight() {
        // Polymorphism: the same call gives a different answer for each subclass.
        Animal[] animals = {new Bird(true), new Bird(false), new Reptile(false), new Reptile(true),
                new Mammal("Small"), new Mammal("Large")};
        int[] expected = {2, 3, 2, 4, 2, 3};
        for (int i = 0; i < animals.length; i++) {
            assertEquals(expected[i], animals[i].getUrgencyWeight());
        }
    }

    @Test
    void conditionIsNotCaseSensitive() throws Exception {
        RescueIncident incident = new RescueIncident(reporter, "INJURED", "Park", false);
        incident.addAnimal(new Mammal("Small"));
        assertEquals(32, calculator.calculatePriority(incident));
    }

    @Test
    void unknownConditionThrowsInvalidPriorityException() {
        RescueIncident incident = new RescueIncident(reporter, "sleepy", "Park", false);
        assertThrows(InvalidPriorityException.class, () -> calculator.calculatePriority(incident));
    }
}
