package storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import model.Animal;
import model.Bird;
import model.Equipment;
import model.Mammal;
import model.RescueIncident;
import model.Reptile;
import people.Reporter;

/**
 * All SQL lives here (database connectivity, MySQL/MariaDB from XAMPP).
 * Every call opens its OWN connection, so threads never share one, and every
 * statement uses ? placeholders (PreparedStatement), which also prevents SQL injection.
 */
public class DatabaseManager {
    private final String url;
    private final String user;
    private final String password;

    public DatabaseManager(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    // One transaction: the incident, its animals and its equipment are saved together or not at all.
    public void saveIncident(RescueIncident incident) throws SQLException {
        String sqlIncident = "INSERT INTO incident (incident_id, reporter_name, reporter_contact, incident_condition, "
                + "location, immediate_danger, priority_score, priority_category, status, assigned_team_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String sqlAnimal = "INSERT INTO animal (incident_id, animal_type, animal_detail) VALUES (?, ?, ?)";
        String sqlEquipment = "INSERT INTO incident_equipment (incident_id, equipment_name) VALUES (?, ?)";
        try (Connection con = DriverManager.getConnection(url, user, password)) {
            con.setAutoCommit(false);
            try (PreparedStatement st = con.prepareStatement(sqlIncident);
                 PreparedStatement stAnimal = con.prepareStatement(sqlAnimal);
                 PreparedStatement stEquipment = con.prepareStatement(sqlEquipment)) {
                st.setString(1, incident.getIncidentId());
                st.setString(2, incident.getReporter().getName());
                st.setString(3, incident.getReporter().getContactNumber());
                st.setString(4, incident.getCondition());
                st.setString(5, incident.getLocation());
                st.setBoolean(6, incident.isImmediateDanger());
                st.setInt(7, incident.getPriorityScore());
                st.setString(8, incident.getPriorityCategory());
                st.setString(9, incident.getStatus());
                st.setString(10, incident.getAssignedTeam() == null ? null : incident.getAssignedTeam().getTeamId());
                st.executeUpdate();
                for (Animal animal : incident.getAnimals()) {
                    String detail = "";
                    if (animal instanceof Bird b) detail = String.valueOf(b.canFly());
                    else if (animal instanceof Reptile r) detail = String.valueOf(r.isVenomous());
                    else if (animal instanceof Mammal m) detail = m.getSize();
                    stAnimal.setString(1, incident.getIncidentId());
                    stAnimal.setString(2, animal.getAnimalType());
                    stAnimal.setString(3, detail);
                    stAnimal.executeUpdate();
                }
                for (Equipment e : incident.getRequiredEquipment()) {
                    stEquipment.setString(1, incident.getIncidentId());
                    stEquipment.setString(2, e.getEquipmentName());
                    stEquipment.executeUpdate();
                }
                con.commit();
            } catch (SQLException e) {
                con.rollback();   // undo the half-finished save
                throw e;
            }
        }
    }

    public void updateIncident(RescueIncident incident) throws SQLException {
        String sql = "UPDATE incident SET priority_score = ?, priority_category = ?, status = ?, assigned_team_id = ? "
                + "WHERE incident_id = ?";
        try (Connection con = DriverManager.getConnection(url, user, password);
             PreparedStatement st = con.prepareStatement(sql)) {
            st.setInt(1, incident.getPriorityScore());
            st.setString(2, incident.getPriorityCategory());
            st.setString(3, incident.getStatus());
            st.setString(4, incident.getAssignedTeam() == null ? null : incident.getAssignedTeam().getTeamId());
            st.setString(5, incident.getIncidentId());
            st.executeUpdate();
        }
    }

    // Used only as a fallback when the incident CSV cannot be read (team assignments are not re-linked).
    public List<RescueIncident> loadIncidents() throws SQLException {
        List<RescueIncident> incidents = new ArrayList<>();
        try (Connection con = DriverManager.getConnection(url, user, password);
             PreparedStatement st = con.prepareStatement("SELECT * FROM incident");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) {
                String id = rs.getString("incident_id");
                Reporter reporter = new Reporter(rs.getString("reporter_name"), rs.getString("reporter_contact"), null);
                RescueIncident incident = new RescueIncident(reporter, rs.getString("incident_condition"),
                        rs.getString("location"), rs.getBoolean("immediate_danger"));
                incident.setIncidentId(id);
                incident.setPriority(rs.getInt("priority_score"), rs.getString("priority_category"));
                incident.setStatus(rs.getString("status"));
                try (PreparedStatement stAnimal = con.prepareStatement(
                        "SELECT animal_type, animal_detail FROM animal WHERE incident_id = ?")) {
                    stAnimal.setString(1, id);
                    try (ResultSet ra = stAnimal.executeQuery()) {
                        while (ra.next()) {
                            String type = ra.getString("animal_type");
                            String detail = ra.getString("animal_detail");
                            if (type.equals("Bird")) incident.addAnimal(new Bird(Boolean.parseBoolean(detail)));
                            else if (type.equals("Reptile")) incident.addAnimal(new Reptile(Boolean.parseBoolean(detail)));
                            else if (type.equals("Mammal")) incident.addAnimal(new Mammal(detail));
                        }
                    }
                }
                try (PreparedStatement stEquipment = con.prepareStatement(
                        "SELECT equipment_name FROM incident_equipment WHERE incident_id = ?")) {
                    stEquipment.setString(1, id);
                    try (ResultSet re = stEquipment.executeQuery()) {
                        while (re.next()) {
                            incident.addRequiredEquipment(new Equipment(re.getString("equipment_name")));
                        }
                    }
                }
                incidents.add(incident);
            }
        }
        return incidents;
    }
}
