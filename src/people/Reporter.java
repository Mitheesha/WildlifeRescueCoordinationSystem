package people;

import java.io.IOException;

import exception.RescueException;
import model.RescueIncident;
import service.IncidentManager;

public class Reporter {
    private final String name;
    private final String contactNumber;
    private IncidentManager manager;

    public Reporter(String name, String contactNumber, IncidentManager manager) {
        this.name = name;
        this.contactNumber = contactNumber;
        this.manager = manager;
    }

    public String getName() { return name; }
    public String getContactNumber() { return contactNumber; }


    public IncidentManager getManager() { return manager; }

    public void setManager(IncidentManager manager) {
        this.manager = manager;
    }

    /** Report Incident. Returns the new incident ID. */
    public String reportIncident(RescueIncident incident) throws RescueException, IOException {
        if (manager == null) {
            throw new IllegalStateException("This reporter is not connected to the system");
        }
        return manager.reportIncident(incident);
    }
}
