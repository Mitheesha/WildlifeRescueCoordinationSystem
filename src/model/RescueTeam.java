package model;

import java.util.ArrayList;
import java.util.List;

import exception.TeamUnavailableException;

public class RescueTeam {
    private final String teamId;
    private final List<String> teamMembers = new ArrayList<>();
    private final List<String> animalCategories = new ArrayList<>();
    private final List<String> rescueSkills = new ArrayList<>();

    private volatile String status;
    private final int maxIncidents;
    private final List<Equipment> equipment = new ArrayList<>();
    private final List<RescueIncident> incidents = new ArrayList<>();

    public String getTeamId() { return teamId; }
    public List<String> getTeamMembers() { return new ArrayList<>(teamMembers); }
    public List<String> getAnimalCategories() { return new ArrayList<>(animalCategories); }
    public List<String> getRescueSkills() { return new ArrayList<>(rescueSkills); }
    public List<Equipment> getEquipment() { return new ArrayList<>(equipment); }
    public String getStatus() { return status; }
    public int getMaxIncidents() { return maxIncidents; }
    public synchronized List<RescueIncident> getIncidents() { return new ArrayList<>(incidents); }

    public RescueTeam(String teamId, int maxIncidents, String status) {
        this.teamId = teamId;
        this.maxIncidents = maxIncidents;
        this.status = status;
    }

    public boolean addMember(String member) {
        return member != null && !member.isBlank() && teamMembers.add(member.trim());
    }

    public boolean addAnimalCategory(String category) {
        return category != null && !category.isBlank() && animalCategories.add(category.trim());
    }

    public boolean addRescueSkill(String skill) {
        return skill != null && !skill.isBlank() && rescueSkills.add(skill.trim());
    }

    public boolean addEquipment(Equipment item) {
        return item != null && !item.getEquipmentName().isBlank() && equipment.add(item);
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public synchronized void addIncident(RescueIncident incident) throws TeamUnavailableException {
        if ("Unavailable".equalsIgnoreCase(status) || incidents.size() >= maxIncidents) {
            throw new TeamUnavailableException(teamId);
        }
        incidents.add(incident);
        incident.setAssignedTeam(this);
        if (incidents.size() >= maxIncidents) {
            setStatus("Assigned");
        }
    }

    public synchronized void removeIncident(RescueIncident incident) {
        if (incidents.remove(incident) && "Assigned".equalsIgnoreCase(status)) {
            setStatus("Available");
        }
    }

    public synchronized int getWorkload() {
        return incidents.size();
    }

    public boolean isAvailable() {
        return !"Unavailable".equalsIgnoreCase(status) && getWorkload() < maxIncidents;
    }

    public boolean hasEquipment(Equipment required) {
        for (Equipment item : equipment) {
            if (item.getEquipmentName().equalsIgnoreCase(required.getEquipmentName())) {
                return true;
            }
        }
        return false;
    }

    public boolean canHandle(String animalType) {
        for (String category : animalCategories) {
            if (category.equalsIgnoreCase(animalType)) {
                return true;
            }
        }
        return false;
    }
}
