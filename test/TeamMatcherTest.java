import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import model.Bird;
import model.Equipment;
import model.Reptile;
import model.RescueIncident;
import model.RescueTeam;
import people.Reporter;
import service.TeamMatcher;

class TeamMatcherTest {
    private final TeamMatcher matcher = new TeamMatcher();
    private final Reporter reporter = new Reporter("Test", "0771234567", null);
    private RescueTeam birdTeam;
    private RescueIncident birdOnRoof;

    @BeforeEach
    void setUp() {
        birdTeam = new RescueTeam("T1", 1, "Available");
        birdTeam.addAnimalCategory("Bird");
        birdTeam.addEquipment(new Equipment("Climbing equipment"));
        birdOnRoof = new RescueIncident(reporter, "trapped", "Rooftop", false);
        birdOnRoof.addAnimal(new Bird(true));
        birdOnRoof.addRequiredEquipment(new Equipment("Climbing equipment"));
    }

    @Test
    void matchingTeamIsSuitable() {
        assertTrue(matcher.isSuitable(birdTeam, birdOnRoof));
    }

    @Test
    void teamThatCannotHandleTheAnimalIsNotSuitable() {
        RescueIncident snake = new RescueIncident(reporter, "trapped", "Drain", false);
        snake.addAnimal(new Reptile(true));
        assertFalse(matcher.isSuitable(birdTeam, snake));
    }

    @Test
    void teamWithoutRequiredEquipmentIsNotSuitable() {
        birdOnRoof.addRequiredEquipment(new Equipment("Ladder"));
        assertFalse(matcher.isSuitable(birdTeam, birdOnRoof));
    }

    @Test
    void fullTeamIsNotSuitable() throws Exception {
        birdTeam.addIncident(new RescueIncident(reporter, "injured", "Park", false));   // capacity 1 is now used
        assertFalse(matcher.isSuitable(birdTeam, birdOnRoof));
    }
}
