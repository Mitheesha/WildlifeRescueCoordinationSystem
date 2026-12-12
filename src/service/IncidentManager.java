package service;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import exception.InvalidAnimalTypeException;
import exception.InvalidDataException;
import exception.InvalidPriorityException;
import exception.InvalidTeamException;
import exception.MissingEquipmentException;
import exception.MissingLocationException;
import exception.RescueException;
import exception.TeamUnavailableException;

import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;

import people.Reporter;

import storage.CsvFileManager;
import storage.DatabaseManager;
import storage.FileManager;

public class IncidentManager {
    private static final Logger LOG = Logger.getLogger(IncidentManager.class.getName());
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1000);

    private final List<RescueIncident> incidents = new CopyOnWriteArrayList<>();
    private final List<RescueTeam> teams = new CopyOnWriteArrayList<>();
    private final PriorityCalculator calculator;
    private final TeamMatcher matcher;

    private final FileManager fileManager =
            new CsvFileManager("data/incidents.csv", "data/teams.csv", "reports/rescue_report.txt");
    private final DatabaseManager database =
            new DatabaseManager("jdbc:mysql://localhost:3306/wildlife_rescue", "root", "");

    public IncidentManager(PriorityCalculator calculator, TeamMatcher matcher) {
        this.calculator = calculator;
        this.matcher = matcher;
    }

    // Load Data
    public void loadData() throws IOException {
        teams.clear();
        incidents.clear();

        teams.addAll(fileManager.loadTeams());

        try {
            incidents.addAll(fileManager.loadIncidents());
        } catch (IOException e) {
            LOG.warning("Incident file could not be read (" + e.getMessage() + "). Trying the database...");

            try {
                incidents.addAll(database.loadIncidents());
            } catch (SQLException ex) {
                LOG.warning("[DB] incidents not loaded: " + ex.getMessage());
            }
        }

        LOG.info("Loaded " + teams.size() + " teams and " + incidents.size() + " incidents");
    }

    // Report Incident
    public String reportIncident(RescueIncident incident) throws RescueException, IOException {
        validateDetails(incident);

        String id = generateIncidentId();
        while (getIncident(id) != null) {
            id = generateIncidentId();
        }
        incident.setIncidentId(id);

        try {
            int score = calculator.calculatePriority(incident);
            incident.setPriority(score, calculator.categorise(score));
        } catch (InvalidPriorityException e) {
            LOG.warning(id + ": " + e.getMessage() + " - marked for manual review");
            incident.setPriority(0, "Review");
        }

        incident.setStatus("Pending");
        fileManager.saveIncident(incident);
        incidents.add(incident);

        LOG.info("Reported " + id + " (" + incident.getPriorityCategory()
                + ", score " + incident.getPriorityScore() + ")");

        try {
            database.saveIncident(incident);
        } catch (SQLException e) {
            LOG.warning("[DB] " + id + " not saved: " + e.getMessage());
        }

        return id;
    }

    public void validateDetails(RescueIncident incident) throws RescueException {
        if (incident == null || incident.getReporter() == null) {
            throw new IllegalArgumentException("An incident needs a reporter");
        }

        Reporter reporter = incident.getReporter();

        if (reporter.getName() == null || reporter.getName().isBlank()) {
            throw new InvalidDataException("the reporter's name is required");
        }

        if (reporter.getContactNumber() == null
                || !reporter.getContactNumber().matches("[0-9+ ]{7,15}")) {
            throw new InvalidDataException("a contact number of 7 to 15 digits is required");
        }

        if (incident.getLocation() == null || incident.getLocation().isBlank()) {
            throw new MissingLocationException();
        }

        if (incident.getNumberOfAnimals() == 0) {
            throw new InvalidAnimalTypeException("no animal was reported");
        }
    }

    public String generateIncidentId() {
        return "INC" + NEXT_ID.incrementAndGet();
    }

    // Assign Rescue Team
    public List<RescueTeam> findTeams(RescueIncident incident) throws IOException {
        if (!"Pending".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalArgumentException("Only pending incidents can be assigned ("
                    + incident.getIncidentId() + " is " + incident.getStatus() + ")");
        }

        List<RescueTeam> suitable = new ArrayList<>();

        for (RescueTeam team : teams) {
            if (matcher.isSuitable(team, incident)) {
                suitable.add(team);
            }
        }

        suitable.sort(Comparator.comparingInt(RescueTeam::getWorkload));

        if (suitable.isEmpty()) {
            holdPending(incident);
        }

        return suitable;
    }

    public void holdPending(RescueIncident incident) throws IOException {
        incident.setStatus("Pending");
        fileManager.saveIncident(incident);

        LOG.info(incident.getIncidentId() + " held pending: no suitable team");

        try {
            database.updateIncident(incident);
        } catch (SQLException e) {
            LOG.warning("[DB] " + incident.getIncidentId() + " not updated: " + e.getMessage());
        }
    }

    public void assign(RescueIncident incident, RescueTeam team) throws RescueException, IOException {
        synchronized (incident) {
            if (!"Pending".equalsIgnoreCase(incident.getStatus())) {
                throw new IllegalArgumentException("Only pending incidents can be assigned");
            }

            if (!team.isAvailable()) {
                throw new TeamUnavailableException(team.getTeamId());
            }

            for (Equipment item : incident.getRequiredEquipment()) {
                if (!team.hasEquipment(item)) {
                    throw new MissingEquipmentException(team.getTeamId(), item.getEquipmentName());
                }
            }

            team.addIncident(incident);
            incident.setStatus("Assigned");
        }

        fileManager.saveIncident(incident);
        fileManager.saveTeams(teams);

        LOG.info("Assigned " + incident.getIncidentId() + " to team " + team.getTeamId());

        try {
            database.updateIncident(incident);
        } catch (SQLException e) {
            LOG.warning("[DB] " + incident.getIncidentId() + " not updated: " + e.getMessage());
        }
    }

    // Update Incident Status
    public void updateStatus(RescueIncident incident, String status) throws IOException {
        String current = incident.getStatus();

        boolean toInProgress = "In Progress".equalsIgnoreCase(status)
                && "Assigned".equalsIgnoreCase(current);

        boolean toCompleted = "Completed".equalsIgnoreCase(status)
                && ("Assigned".equalsIgnoreCase(current) || "In Progress".equalsIgnoreCase(current));

        if (!toInProgress && !toCompleted) {
            throw new IllegalArgumentException("Status change not allowed: " + current + " -> " + status);
        }

        incident.setStatus(toCompleted ? "Completed" : "In Progress");

        if (toCompleted && incident.getAssignedTeam() != null) {
            incident.getAssignedTeam().removeIncident(incident);
        }

        fileManager.saveIncident(incident);
        fileManager.saveTeams(teams);

        LOG.info(incident.getIncidentId() + " status changed: "
                + current + " -> " + incident.getStatus());

        try {
            database.updateIncident(incident);
        } catch (SQLException e) {
            LOG.warning("[DB] " + incident.getIncidentId() + " not updated: " + e.getMessage());
        }
    }

    // Register Rescue Team
    public synchronized void registerTeam(RescueTeam team) throws RescueException, IOException {
        validateTeam(team);
        teams.add(team);
        fileManager.saveTeams(teams);

        LOG.info("Registered team " + team.getTeamId());
    }

    public void validateTeam(RescueTeam team) throws RescueException {
        if (team.getTeamId() == null || !team.getTeamId().matches("[A-Za-z0-9]{1,10}")) {
            throw new InvalidTeamException("the team ID must be 1 to 10 letters or digits");
        }

        for (RescueTeam existing : teams) {
            if (existing.getTeamId().equalsIgnoreCase(team.getTeamId())) {
                throw new InvalidTeamException("team ID " + team.getTeamId() + " is already used");
            }
        }

        if (team.getMaxIncidents() < 1) {
            throw new InvalidTeamException("the maximum number of incidents must be at least 1");
        }

        if (team.getTeamMembers().isEmpty()) {
            throw new InvalidTeamException("a team needs at least one member");
        }

        if (team.getAnimalCategories().isEmpty()) {
            throw new InvalidTeamException("a team must handle at least one animal category");
        }

        for (String category : team.getAnimalCategories()) {
            if (!(category.equalsIgnoreCase("Bird")
                    || category.equalsIgnoreCase("Reptile")
                    || category.equalsIgnoreCase("Mammal"))) {
                throw new InvalidAnimalTypeException(category);
            }
        }

        if (!("Available".equalsIgnoreCase(team.getStatus())
                || "Unavailable".equalsIgnoreCase(team.getStatus()))) {
            throw new InvalidTeamException("a new team's status must be Available or Unavailable");
        }
    }

    // View Incident
    public RescueIncident getIncident(String incidentId) {
        for (RescueIncident incident : incidents) {
            if (incident.getIncidentId() != null
                    && incident.getIncidentId().equalsIgnoreCase(incidentId)) {
                return incident;
            }
        }

        return null;
    }

    public List<RescueIncident> getIncidents() {
        List<RescueIncident> sorted = new ArrayList<>(incidents);
        sorted.sort(Comparator.comparingInt(RescueIncident::getPriorityScore).reversed());

        return sorted;
    }

    public List<RescueIncident> getByStatus(String status) {
        List<RescueIncident> result = new ArrayList<>();

        for (RescueIncident incident : getIncidents()) {
            if (incident.getStatus().equalsIgnoreCase(status)) {
                result.add(incident);
            }
        }

        return result;
    }

    // Generate Rescue Report
    public void generateReport() throws IOException {
        List<RescueIncident> reportItems = new ArrayList<>(getByStatus("Completed"));
        reportItems.addAll(getByStatus("Pending"));

        fileManager.saveReport(reportItems);

        LOG.info("Rescue report generated (" + reportItems.size() + " incidents)");
    }
}
