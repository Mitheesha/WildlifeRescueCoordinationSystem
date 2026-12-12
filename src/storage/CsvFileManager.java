package storage;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import exception.*;
import model.Animal;
import model.Bird;
import model.Equipment;
import model.Mammal;
import model.RescueIncident;
import model.RescueTeam;
import model.Reptile;
import people.Reporter;

public class CsvFileManager implements FileManager {
    private static final Logger LOG = Logger.getLogger(CsvFileManager.class.getName());

    private static final String INCIDENT_HEADER = "incidentId,reporterName,reporterContact,condition,location,"
            + "immediateDanger,priorityScore,priorityCategory,status,assignedTeamId,animals,requiredEquipment";
    private static final String TEAM_HEADER =
            "teamId,status,maxIncidents,members,animalCategories,rescueSkills,equipment";

    private final String incidentFile;
    private final String teamFile;
    private final String reportFile;
    private final Map<String, RescueTeam> loadedTeams = new HashMap<>();

    public CsvFileManager(String incidentFile, String teamFile, String reportFile) {
        this.incidentFile = incidentFile;
        this.teamFile = teamFile;
        this.reportFile = reportFile;
    }

    // Load Rescue Teams
    @Override
    public List<RescueTeam> loadTeams() throws IOException {
        List<RescueTeam> teams = new ArrayList<>();
        loadedTeams.clear();

        try (BufferedReader reader = new BufferedReader(new FileReader(teamFile))) {
            reader.readLine();

            String line;
            int lineNo = 1;

            while ((line = reader.readLine()) != null) {
                lineNo++;

                if (line.isBlank()) {
                    continue;
                }

                try {
                    String[] p = line.split(",", -1);

                    if (p.length != 7) {
                        throw new InvalidDataException("expected 7 columns but found " + p.length);
                    }

                    String status = p[1].trim();

                    if (!(status.equals("Available") || status.equals("Assigned")
                            || status.equals("Unavailable"))) {
                        throw new InvalidDataException("unknown team status '" + status + "'");
                    }

                    int max = Integer.parseInt(p[2].trim());

                    if (max < 1) {
                        throw new InvalidDataException("maximum incidents must be at least 1");
                    }

                    RescueTeam team = new RescueTeam(p[0].trim(), max,
                            status.equals("Assigned") ? "Available" : status);

                    for (String member : p[3].split(";")) {
                        team.addMember(member);
                    }

                    for (String category : p[4].split(";")) {
                        team.addAnimalCategory(category);
                    }

                    for (String skill : p[5].split(";")) {
                        team.addRescueSkill(skill);
                    }

                    for (String item : p[6].split(";")) {
                        team.addEquipment(new Equipment(item.trim()));
                    }

                    if (loadedTeams.containsKey(team.getTeamId())) {
                        throw new InvalidDataException("duplicate team ID " + team.getTeamId());
                    }

                    loadedTeams.put(team.getTeamId(), team);
                    teams.add(team);

                } catch (InvalidDataException | NumberFormatException e) {
                    LOG.warning("Skipping " + teamFile + " line " + lineNo + ": " + e.getMessage());
                }
            }
        }

        return teams;
    }

    // Load Rescue Incidents
    @Override
    public List<RescueIncident> loadIncidents() throws IOException {
        List<RescueIncident> incidents = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(incidentFile))) {
            reader.readLine();

            String line;
            int lineNo = 1;

            while ((line = reader.readLine()) != null) {
                lineNo++;

                if (line.isBlank()) {
                    continue;
                }

                try {
                    String[] p = line.split(",", -1);

                    if (p.length != 12) {
                        throw new InvalidDataException("expected 12 columns but found " + p.length);
                    }

                    String id = p[0].trim();

                    if (!seen.add(id)) {
                        throw new DuplicateIncidentIdException(id);
                    }

                    String status = p[8].trim();

                    if (!(status.equals("Pending") || status.equals("Assigned")
                            || status.equals("In Progress") || status.equals("Completed"))) {
                        throw new InvalidDataException("unknown incident status '" + status + "'");
                    }

                    Reporter reporter = new Reporter(p[1].trim(), p[2].trim(), null);

                    RescueIncident incident = new RescueIncident(reporter, p[3].trim(), p[4].trim(),
                            Boolean.parseBoolean(p[5].trim()));

                    incident.setIncidentId(id);
                    incident.setPriority(Integer.parseInt(p[6].trim()), p[7].trim());
                    incident.setStatus(status);

                    for (String entry : p[10].split(";")) {
                        if (!entry.isBlank()) {
                            incident.addAnimal(parseAnimal(entry));
                        }
                    }

                    for (String item : p[11].split(";")) {
                        incident.addRequiredEquipment(new Equipment(item.trim()));
                    }

                    relinkTeam(incident, p[9].trim());
                    incidents.add(incident);

                } catch (RescueException | IllegalArgumentException e) {
                    LOG.warning("Skipping " + incidentFile + " line " + lineNo + ": " + e.getMessage());
                }
            }
        }

        return incidents;
    }

    private Animal parseAnimal(String entry) throws RescueException {
        String[] kv = entry.split(":");

        if (kv.length != 2) {
            throw new InvalidDataException("bad animal entry '" + entry + "'");
        }

        switch (kv[0].trim()) {
            case "Bird":
                return new Bird(Boolean.parseBoolean(kv[1].trim()));

            case "Reptile":
                return new Reptile(Boolean.parseBoolean(kv[1].trim()));

            case "Mammal":
                return new Mammal(kv[1].trim());

            default:
                throw new InvalidAnimalTypeException(kv[0].trim());
        }
    }

    private void relinkTeam(RescueIncident incident, String teamId) {
        if (teamId.isEmpty()) {
            return;
        }

        RescueTeam team = loadedTeams.get(teamId);

        if (team == null) {
            LOG.warning(incident.getIncidentId() + " refers to unknown team " + teamId);
            return;
        }

        try {
            team.addIncident(incident);

            if ("Completed".equals(incident.getStatus())) {
                team.removeIncident(incident);
            }
        } catch (TeamUnavailableException e) {
            LOG.warning("Could not re-link " + incident.getIncidentId() + " (" + e.getMessage() + ")");
        }
    }

    // Remove characters that would affect CSV columns
    private String clean(String text) {
        return text == null ? "" : text.replace(",", " ").replace(";", " ").trim();
    }

    // Save Rescue Incident
    @Override
    public synchronized void saveIncident(RescueIncident incident) throws IOException {
        StringBuilder animals = new StringBuilder();

        for (Animal animal : incident.getAnimals()) {
            if (animals.length() > 0) {
                animals.append(";");
            }

            if (animal instanceof Bird b) {
                animals.append("Bird:").append(b.canFly());
            } else if (animal instanceof Reptile r) {
                animals.append("Reptile:").append(r.isVenomous());
            } else if (animal instanceof Mammal m) {
                animals.append("Mammal:").append(m.getSize());
            }
        }

        List<String> items = new ArrayList<>();

        for (Equipment e : incident.getRequiredEquipment()) {
            items.add(clean(e.getEquipmentName()));
        }

        String teamId = incident.getAssignedTeam() == null
                ? "" : incident.getAssignedTeam().getTeamId();

        String line = String.join(",",
                incident.getIncidentId(),
                clean(incident.getReporter().getName()),
                clean(incident.getReporter().getContactNumber()),
                clean(incident.getCondition()),
                clean(incident.getLocation()),
                String.valueOf(incident.isImmediateDanger()),
                String.valueOf(incident.getPriorityScore()),
                incident.getPriorityCategory(),
                incident.getStatus(),
                teamId,
                animals.toString(),
                String.join(";", items));

        File file = new File(incidentFile);

        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }

        List<String> lines = file.exists()
                ? new ArrayList<>(Files.readAllLines(file.toPath())) : new ArrayList<>();

        if (lines.isEmpty()) {
            lines.add(INCIDENT_HEADER);
        }

        boolean replaced = false;

        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).startsWith(incident.getIncidentId() + ",")) {
                lines.set(i, line);
                replaced = true;
                break;
            }
        }

        if (!replaced) {
            lines.add(line);
        }

        Files.write(file.toPath(), lines);
    }

    // Save Rescue Teams
    @Override
    public synchronized void saveTeams(List<RescueTeam> teams) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(TEAM_HEADER);

        for (RescueTeam team : teams) {
            List<String> members = new ArrayList<>();

            for (String member : team.getTeamMembers()) {
                members.add(clean(member));
            }

            List<String> skills = new ArrayList<>();

            for (String skill : team.getRescueSkills()) {
                skills.add(clean(skill));
            }

            List<String> items = new ArrayList<>();

            for (Equipment e : team.getEquipment()) {
                items.add(clean(e.getEquipmentName()));
            }

            lines.add(String.join(",",
                    team.getTeamId(),
                    team.getStatus(),
                    String.valueOf(team.getMaxIncidents()),
                    String.join(";", members),
                    String.join(";", team.getAnimalCategories()),
                    String.join(";", skills),
                    String.join(";", items)));
        }

        File file = new File(teamFile);

        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }

        Files.write(file.toPath(), lines);
    }

    // Generate Rescue Report
    @Override
    public synchronized void saveReport(List<RescueIncident> incidents) throws IOException {
        List<String> lines = new ArrayList<>();

        lines.add("URBAN WILDLIFE RESCUE - INCIDENT REPORT");
        lines.add("Generated: " + LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));

        for (String section : new String[]{"Completed", "Pending"}) {
            List<String> rows = new ArrayList<>();

            for (RescueIncident incident : incidents) {
                if (incident.getStatus().equalsIgnoreCase(section)) {
                    rows.add("  " + incident.getDetails());
                }
            }

            lines.add("");
            lines.add(section.toUpperCase() + " INCIDENTS (" + rows.size() + ")");

            if (rows.isEmpty()) {
                lines.add("  None found.");
            }

            lines.addAll(rows);
        }

        File file = new File(reportFile);

        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }

        Files.write(file.toPath(), lines);
    }
}
