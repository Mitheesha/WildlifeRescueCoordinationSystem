package people;

import java.util.List;

import model.RescueIncident;
import service.IncidentManager;

public abstract class StaffMember extends Reporter {
    protected final String staffId;             // protected (#): visible to subclasses

    public StaffMember(String name, String contactNumber, IncidentManager manager, String staffId) {
        super(name, contactNumber, manager);
        this.staffId = staffId;
    }

    public String getStaffId() {
        return staffId;
    }

    /** View Incident (all incidents) */
    public List<RescueIncident> viewIncidents() {
        return getManager().getIncidents();
    }

    /** View Incident (one incident) */
    public String viewIncident(String incidentId) {
        RescueIncident incident = getManager().getIncident(incidentId);
        if (incident == null) {
            return "No incident found with ID " + incidentId;
        }
        return incident.getDetails();
    }
}
