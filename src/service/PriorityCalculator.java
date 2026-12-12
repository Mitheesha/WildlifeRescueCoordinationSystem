package service;

import exception.InvalidPriorityException;
import model.Animal;
import model.RescueIncident;

/**
 Works out how urgent an incident is

 Score = condition + immediate danger + animals + location risk
 condition : injured 30, trapped 25, abandoned 15, displaced 10
 danger    : 30 if yes
 animals   : sum of each animal's urgency weight, capped at 20
 location  : road/highway 15, roof/tree 10, water/drain/canal/river 10
 Category    : 70+ Critical, 50-69 High, 30-49 Medium, below 30 Low
 */

public class PriorityCalculator {

    public int calculatePriority(RescueIncident incident) throws InvalidPriorityException {
        String condition = incident.getCondition() == null ? "" : incident.getCondition().trim().toLowerCase();
        int score;
        switch (condition) {
            case "injured":   score = 30; break;
            case "trapped":   score = 25; break;
            case "abandoned": score = 15; break;
            case "displaced": score = 10; break;
            default:
                throw new InvalidPriorityException("unknown condition '" + incident.getCondition() + "'");
        }

        if (incident.isImmediateDanger()) {
            score += 30;
        }

        int animalPoints = 0;
        for (Animal animal : incident.getAnimals()) {
            animalPoints += animal.getUrgencyWeight();
        }
        score += Math.min(animalPoints, 20);

        String place = incident.getLocation() == null ? "" : incident.getLocation().toLowerCase();
        if (place.contains("road") || place.contains("highway")) {
            score += 15;
        } else if (place.contains("roof") || place.contains("tree")) {
            score += 10;
        } else if (place.contains("water") || place.contains("drain") || place.contains("canal")
                || place.contains("river")) {
            score += 10;
        }
        return score;
    }

    public String categorise(int score) {
        if (score >= 70) return "Critical";
        if (score >= 50) return "High";
        if (score >= 30) return "Medium";
        return "Low";
    }
}
