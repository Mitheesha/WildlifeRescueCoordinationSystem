package storage;

import java.io.IOException;
import java.util.List;

import model.RescueIncident;
import model.RescueTeam;

public interface FileManager {
    List<RescueIncident> loadIncidents() throws IOException;

    List<RescueTeam> loadTeams() throws IOException;

    void saveIncident(RescueIncident incident) throws IOException;

    void saveTeams(List<RescueTeam> teams) throws IOException;

    void saveReport(List<RescueIncident> incidents) throws IOException;
}
