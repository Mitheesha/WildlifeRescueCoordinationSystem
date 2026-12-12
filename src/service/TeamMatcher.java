package service;

import model.Animal;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;

// Decides whether one team can take one incident
public class TeamMatcher {

    // availability and current workload
    public boolean isSuitable(RescueTeam team, RescueIncident incident) {
        if (!team.isAvailable()) {
            return false;
        }

        // animal type compatibility
        for (Animal animal : incident.getAnimals()) {
            if (!team.canHandle(animal.getAnimalType())) {
                return false;
            }
        }

        // required equipment
        for (Equipment item : incident.getRequiredEquipment()) {
            if (!team.hasEquipment(item)) {
                return false;
            }
        }
        return true;
    }
}
