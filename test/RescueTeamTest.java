import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import model.Equipment;
import model.Mammal;
import model.RescueIncident;
import model.RescueTeam;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import exception.TeamUnavailableException;
import people.Reporter;

class RescueTeamTest {
    private final Reporter reporter = new Reporter("Test", "0771234567", null);
    private RescueTeam team;

    @BeforeEach
    void setUp() {
        team = new RescueTeam("T1", 2, "Available");
        team.addAnimalCategory("Bird");
        team.addEquipment(new Equipment("Animal carrier"));
    }

    @Test
    void addIncidentLinksBothEndsOfTheAssociation() throws Exception {
        RescueIncident incident = new RescueIncident(reporter, "injured", "Park", false);
        team.addIncident(incident);
        assertSame(team, incident.getAssignedTeam());
        assertEquals(1, team.getWorkload());
    }

    @Test
    void fullTeamRefusesMoreWorkAndBecomesAssigned() throws Exception {
        team.addIncident(new RescueIncident(reporter, "injured", "Park", false));
        team.addIncident(new RescueIncident(reporter, "injured", "Park", false));
        assertEquals("Assigned", team.getStatus());
        assertFalse(team.isAvailable());
        assertThrows(TeamUnavailableException.class,
                () -> team.addIncident(new RescueIncident(reporter, "injured", "Park", false)));
        assertEquals(2, team.getWorkload());
    }

    @Test
    void completingAnIncidentFreesAPlace() throws Exception {
        RescueIncident first = new RescueIncident(reporter, "injured", "Park", false);
        team.addIncident(first);
        team.addIncident(new RescueIncident(reporter, "injured", "Park", false));
        team.removeIncident(first);
        assertEquals("Available", team.getStatus());
        assertTrue(team.isAvailable());
        assertSame(team, first.getAssignedTeam());              // the incident keeps its team for the report
    }

    @Test
    void unavailableTeamRefusesWork() {
        RescueTeam offDuty = new RescueTeam("T2", 3, "Unavailable");
        assertFalse(offDuty.isAvailable());
        assertThrows(TeamUnavailableException.class,
                () -> offDuty.addIncident(new RescueIncident(reporter, "injured", "Park", false)));
    }

    @Test
    void equipmentAndAnimalChecksIgnoreCase() {
        assertTrue(team.hasEquipment(new Equipment("ANIMAL CARRIER")));
        assertFalse(team.hasEquipment(new Equipment("Ladder")));
        assertTrue(team.canHandle("bird"));
        assertFalse(team.canHandle("Reptile"));
    }

    @Test
    void blankValuesAreRefused() {
        assertFalse(team.addMember("  "));
        assertFalse(team.addAnimalCategory(""));
        assertFalse(team.addEquipment(new Equipment(" ")));
        assertTrue(team.addMember("Kasun"));
    }

    @Test
    void mammalSizeIsValidated() {
        assertThrows(IllegalArgumentException.class, () -> new Mammal("Huge"));
        assertEquals("Large", new Mammal("large").getSize());
    }
}
