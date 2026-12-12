package people;

import java.io.IOException;
import java.util.List;

import exception.RescueException;
import model.RescueIncident;
import model.RescueTeam;
import service.IncidentManager;

public class RescueCoordinator extends StaffMember {
    private final String region;                // the area this coordinator is responsible for

    public RescueCoordinator(String name, String contactNumber, IncidentManager manager,
                             String staffId, String region) {
        super(name, contactNumber, manager, staffId);
        this.region = region;
    }

    public String getRegion() {
        return region;
    }

    /** Register Rescue Team */
    public void registerTeam(RescueTeam team) throws RescueException, IOException {
        getManager().registerTeam(team);
    }

    /** Assign Rescue Team */
    public List<RescueTeam> searchTeams(RescueIncident incident) throws IOException {
        return getManager().findTeams(incident);
    }

    /** Assign Rescue Team. */
    public void assign(RescueIncident incident, RescueTeam team) throws RescueException, IOException {
        getManager().assign(incident, team);
    }

    /** Update Incident Status */
    public void updateStatus(RescueIncident incident, String status) throws IOException {
        getManager().updateStatus(incident, status);
    }

    /** Generate Rescue Report */
    public void generateReport() throws IOException {
        getManager().generateReport();
    }
}
