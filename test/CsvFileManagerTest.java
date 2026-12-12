import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import model.Bird;
import model.Equipment;
import model.Mammal;
import model.RescueIncident;
import model.RescueTeam;
import people.Reporter;
import storage.CsvFileManager;

class CsvFileManagerTest {
    private static final String INCIDENT_HEADER = "incidentId,reporterName,reporterContact,condition,location,"
            + "immediateDanger,priorityScore,priorityCategory,status,assignedTeamId,animals,requiredEquipment";

    @TempDir
    Path tempDir;

    private CsvFileManager files;
    private Path incidentFile;
    private Path teamFile;

    @BeforeEach
    void setUp() {
        incidentFile = tempDir.resolve("incidents.csv");
        teamFile = tempDir.resolve("teams.csv");
        files = new CsvFileManager(incidentFile.toString(), teamFile.toString(), tempDir.resolve("report.txt").toString());
    }

    private RescueIncident sampleIncident(String id, String status) {
        RescueIncident incident = new RescueIncident(new Reporter("Sarah", "0712223334", null), "injured", "Main road", true);
        incident.setIncidentId(id);
        incident.addAnimal(new Bird(false));
        incident.addAnimal(new Mammal("Large"));
        incident.addRequiredEquipment(new Equipment("Animal carrier"));
        incident.setPriority(81, "Critical");
        incident.setStatus(status);
        return incident;
    }

    @Test
    void incidentIsSavedAndLoadedBackWithTheRightAnimalSubclasses() throws Exception {
        files.saveIncident(sampleIncident("INC1", "Pending"));
        List<RescueIncident> loaded = files.loadIncidents();

        assertEquals(1, loaded.size());
        RescueIncident incident = loaded.get(0);
        assertEquals("INC1", incident.getIncidentId());
        assertEquals("Critical", incident.getPriorityCategory());
        assertEquals("Pending", incident.getStatus());
        assertTrue(incident.getAnimals().get(0) instanceof Bird);
        assertFalse(((Bird) incident.getAnimals().get(0)).canFly());
        assertEquals("Large", ((Mammal) incident.getAnimals().get(1)).getSize());
        assertEquals("Animal carrier", incident.getRequiredEquipment().get(0).getEquipmentName());
    }

    @Test
    void savingTheSameIncidentAgainUpdatesItsLine() throws Exception {
        RescueIncident incident = sampleIncident("INC1", "Pending");
        files.saveIncident(incident);
        incident.setStatus("Completed");
        files.saveIncident(incident);

        assertEquals(2, Files.readAllLines(incidentFile).size());   // header + one line, not two
        assertEquals("Completed", files.loadIncidents().get(0).getStatus());
    }

    @Test
    void commasInUserInputDoNotBreakTheColumns() throws Exception {
        RescueIncident incident = new RescueIncident(new Reporter("Ravi", "0755556667", null), "trapped",
                "Main road, Colombo", false);
        incident.setIncidentId("INC2");
        incident.addAnimal(new Bird(true));
        incident.setStatus("Pending");
        files.saveIncident(incident);
        assertEquals(1, files.loadIncidents().size());
    }

    @Test
    void badCsvLinesAreSkippedAndGoodLinesStillLoad() throws Exception {
        Files.write(incidentFile, List.of(
                INCIDENT_HEADER,
                "INC1,Sarah,0712223334,injured,Park,false,32,Medium,Pending,,Bird:true,",       // good
                "INC2,Too few columns",                                                         // wrong column count
                "INC1,Copy,0712223334,injured,Park,false,32,Medium,Pending,,Bird:true,",        // duplicate ID
                "INC3,Ama,0701112223,injured,Canal,false,52,High,Pending,,Fish:true,",          // invalid animal type
                "INC4,Kamal,0714445556,injured,Park,false,abc,Medium,Pending,,Bird:true,",      // score is not a number
                "INC5,Nimal,0714445556,injured,Park,false,32,Medium,Lost,,Bird:true,"));        // unknown status
        List<RescueIncident> loaded = files.loadIncidents();
        assertEquals(1, loaded.size());
        assertEquals("INC1", loaded.get(0).getIncidentId());
    }

    @Test
    void missingFileThrowsIOException() {
        assertThrows(IOException.class, () -> files.loadIncidents());
        assertThrows(IOException.class, () -> files.loadTeams());
    }

    @Test
    void teamsAreSavedAndLoadedBack() throws Exception {
        RescueTeam team = new RescueTeam("T1", 2, "Available");
        team.addMember("Kasun");
        team.addMember("Dilini");
        team.addAnimalCategory("Bird");
        team.addRescueSkill("First aid");
        team.addEquipment(new Equipment("Animal carrier"));
        files.saveTeams(List.of(team));

        RescueTeam loaded = files.loadTeams().get(0);
        assertEquals("T1", loaded.getTeamId());
        assertEquals(2, loaded.getMaxIncidents());
        assertEquals(List.of("Kasun", "Dilini"), loaded.getTeamMembers());
        assertTrue(loaded.canHandle("Bird"));
        assertTrue(loaded.hasEquipment(new Equipment("Animal carrier")));
    }

    @Test
    void assignmentsAreRelinkedToTheirTeamAfterLoading() throws Exception {
        Files.write(teamFile, List.of("teamId,status,maxIncidents,members,animalCategories,rescueSkills,equipment",
                "T1,Assigned,2,Kasun,Bird,First aid,Animal carrier"));
        Files.write(incidentFile, List.of(INCIDENT_HEADER,
                "INC1,Sarah,0712223334,injured,Park,false,32,Medium,Assigned,T1,Bird:true,",
                "INC2,Ravi,0755556667,injured,Park,false,32,Medium,Completed,T1,Bird:true,"));
        RescueTeam team = files.loadTeams().get(0);
        List<RescueIncident> incidents = files.loadIncidents();

        assertSame(team, incidents.get(0).getAssignedTeam());
        assertSame(team, incidents.get(1).getAssignedTeam());   // completed work still shows its team
        assertEquals(1, team.getWorkload());                     // but only the open incident counts
        assertTrue(team.isAvailable());
    }

    @Test
    void reportListsCompletedAndPendingIncidents() throws Exception {
        files.saveReport(List.of(sampleIncident("INC1", "Completed"), sampleIncident("INC2", "Pending")));
        String report = Files.readString(tempDir.resolve("report.txt"));
        assertTrue(report.contains("COMPLETED INCIDENTS (1)"));
        assertTrue(report.contains("PENDING INCIDENTS (1)"));
    }
}
