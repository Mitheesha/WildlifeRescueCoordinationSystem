package model;

import java.util.ArrayList;
import java.util.List;

import people.Reporter;

public class RescueIncident {
    private String incidentId;
    private final String condition;             // injured, trapped, displaced or abandoned
    private final String location;
    private final boolean immediateDanger;
    private int priorityScore;
    private String priorityCategory = "Unassessed";
    private volatile String status = "New";     // New -> Pending -> Assigned -> In Progress -> Completed
    private final Reporter reporter;                                        // association -> 1 Reporter
    private final List<Animal> animals = new ArrayList<>();                 // association -> 0..* Animal
    private final List<Equipment> requiredEquipment = new ArrayList<>();    // association -> 0..* Equipment
    private volatile RescueTeam assignedTeam;                               // bi-directional with RescueTeam (0..1)

    public RescueIncident(Reporter reporter, String condition, String location, boolean immediateDanger) {
        this.reporter = reporter;
        this.condition = condition;
        this.location = location;
        this.immediateDanger = immediateDanger;
    }

    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    public boolean addAnimal(Animal animal) {
        if (animal == null) {
            return false;
        }
        return animals.add(animal);
    }

    public boolean addRequiredEquipment(Equipment equipment) {
        if (equipment == null || equipment.getEquipmentName().isBlank()) {
            return false;
        }
        return requiredEquipment.add(equipment);
    }

    // package-private (~): only RescueTeam.addIncident() calls this, so both ends of the
    // two-way association are always updated together and can never disagree.
    synchronized void setAssignedTeam(RescueTeam team) {
        this.assignedTeam = team;
    }

    public void setPriority(int score, String category) {
        this.priorityScore = score;
        this.priorityCategory = category;
    }

    public synchronized void setStatus(String status) {
        this.status = status;
    }

    public String getIncidentId() { return incidentId; }
    public Reporter getReporter() { return reporter; }
    public String getCondition() { return condition; }
    public String getLocation() { return location; }
    public boolean isImmediateDanger() { return immediateDanger; }
    public List<Animal> getAnimals() { return new ArrayList<>(animals); }      // a copy, so callers cannot change ours
    public int getNumberOfAnimals() { return animals.size(); }
    public List<Equipment> getRequiredEquipment() { return new ArrayList<>(requiredEquipment); }
    public int getPriorityScore() { return priorityScore; }
    public String getPriorityCategory() { return priorityCategory; }
    public String getStatus() { return status; }
    public RescueTeam getAssignedTeam() { return assignedTeam; }

    public String getDetails() {
        StringBuilder types = new StringBuilder();
        for (Animal animal : animals) {
            if (types.length() > 0) types.append(", ");
            types.append(animal.getAnimalType());
        }
        String team = assignedTeam == null ? "none" : assignedTeam.getTeamId();
        return String.format("%-8s | %-9s at %-22s | %-10s %3d | %-11s | team: %-4s | animals: %s",
                incidentId, condition, location, priorityCategory, priorityScore, status, team, types);
    }
}
