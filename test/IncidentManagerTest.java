import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import exception.InvalidAnimalTypeException;
import exception.InvalidDataException;
import exception.InvalidTeamException;
import exception.MissingEquipmentException;
import exception.MissingLocationException;
import exception.TeamUnavailableException;
import model.Bird;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;
import people.Reporter;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;

/**
 * Input validation and error handling
 * Every test here is rejected BEFORE anything is saved, so the real data files are never changed.
 * Saving and loading are tested in CsvFileManagerTest with temporary files.
 */
class IncidentManagerTest {
    private IncidentManager manager;
    private Reporter reporter;

    @BeforeEach
    void setUp() {
        manager = new IncidentManager(new PriorityCalculator(), new TeamMatcher());
        reporter = new Reporter("Test", "0771234567", manager);
    }

    private RescueIncident pendingBird(String location) {
        RescueIncident incident = new RescueIncident(reporter, "injured", location, false);
        incident.addAnimal(new Bird(true));
        incident.setStatus("Pending");
        return incident;
    }

    @Test
    void validIncidentPassesValidation() {
        assertDoesNotThrow(() -> manager.validateDetails(pendingBird("Park")));
    }

    @Test
    void missingLocationIsRejected() {
        assertThrows(MissingLocationException.class, () -> manager.validateDetails(pendingBird("   ")));
    }

    @Test
    void incidentWithNoAnimalIsRejected() {
        RescueIncident empty = new RescueIncident(reporter, "injured", "Park", false);
        assertThrows(InvalidAnimalTypeException.class, () -> manager.validateDetails(empty));
    }

    @Test
    void invalidContactNumberIsRejected() {
        RescueIncident incident = new RescueIncident(new Reporter("Test", "abc", manager), "injured", "Park", false);
        incident.addAnimal(new Bird(true));
        assertThrows(InvalidDataException.class, () -> manager.validateDetails(incident));
    }

    @Test
    void invalidTeamDetailsAreRejected() {
        RescueTeam noMembers = new RescueTeam("T9", 2, "Available");
        noMembers.addAnimalCategory("Bird");
        assertThrows(InvalidTeamException.class, () -> manager.validateTeam(noMembers));

        RescueTeam zeroCapacity = new RescueTeam("T9", 0, "Available");
        assertThrows(InvalidTeamException.class, () -> manager.validateTeam(zeroCapacity));

        RescueTeam fishTeam = new RescueTeam("T9", 2, "Available");
        fishTeam.addMember("Ann");
        fishTeam.addAnimalCategory("Fish");
        assertThrows(InvalidAnimalTypeException.class, () -> manager.validateTeam(fishTeam));
    }

    @Test
    void assigningAnUnavailableTeamIsRejected() {
        RescueTeam offDuty = new RescueTeam("T1", 2, "Unavailable");
        offDuty.addAnimalCategory("Bird");
        assertThrows(TeamUnavailableException.class, () -> manager.assign(pendingBird("Park"), offDuty));
    }

    @Test
    void assigningATeamWithoutTheEquipmentIsRejected() {
        RescueTeam team = new RescueTeam("T1", 2, "Available");
        team.addAnimalCategory("Bird");
        RescueIncident needsLadder = pendingBird("Tree");
        needsLadder.addRequiredEquipment(new Equipment("Ladder"));
        assertThrows(MissingEquipmentException.class, () -> manager.assign(needsLadder, team));
    }

    @Test
    void onlyPendingIncidentsCanBeAssigned() {
        RescueIncident notPending = pendingBird("Park");
        notPending.setStatus("Completed");
        assertThrows(IllegalArgumentException.class, () -> manager.findTeams(notPending));
    }

    @Test
    void statusCannotJumpFromPendingToCompleted() {
        assertThrows(IllegalArgumentException.class, () -> manager.updateStatus(pendingBird("Park"), "Completed"));
    }

    @Test
    void generatedIncidentIdsDiffer() {
        assertNotEquals(manager.generateIncidentId(), manager.generateIncidentId());
    }
}
