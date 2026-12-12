import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import exception.InvalidAnimalTypeException;
import exception.InvalidPriorityException;
import exception.RescueException;
import exception.TeamUnavailableException;
import model.Animal;
import model.Bird;
import model.Equipment;
import model.Mammal;
import model.RescueIncident;
import model.RescueTeam;
import model.Reptile;
import people.Reporter;
import people.RescueCoordinator;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;
import storage.CsvFileManager;

public class Main {

    private static final Scanner IN = new Scanner(System.in);
    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) {

        // logging setup

        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT %4$-7s %5$s%6$s%n");

        for (Handler handler : Logger.getLogger("").getHandlers()) {
            handler.setLevel(Level.WARNING);
            handler.setFormatter(new SimpleFormatter());
        }

        try {
            Files.createDirectories(Path.of("logs"));

            FileHandler logFile = new FileHandler("logs/rescue.log", true);
            logFile.setFormatter(new SimpleFormatter());

            Logger.getLogger("wildliferescue").addHandler(logFile);

        } catch (IOException e) {
            System.out.println("Log file could not be opened (" + e.getMessage()
                    + "). Logging to the console only.");
        }

        LOG.info("Application started");

        // loading data

        IncidentManager manager = new IncidentManager(
                new PriorityCalculator(), new TeamMatcher());

        try {
            manager.loadData();
        } catch (IOException e) {
            System.out.println("Could not load data (" + e.getMessage()
                    + "). Starting with empty lists.");
        }

        System.out.println("Loaded " + manager.getIncidents().size() + " incidents.");

        RescueCoordinator coordinator = new RescueCoordinator(
                "Malsha Silva", "0779876543", manager, "S001", "Western");

        // main menu

        boolean running = true;

        while (running) {

            System.out.println();
            System.out.println("=== Urban Wildlife Rescue Coordination System ===");
            System.out.println(" 1 Report incident          5 Assign rescue team");
            System.out.println(" 2 View all incidents       6 Update incident status");
            System.out.println(" 3 View one incident        7 Generate rescue report");
            System.out.println(" 4 Register rescue team     8 Concurrency demo");
            System.out.println(" 9 Error-handling demo      0 Exit");

            String choice = askText("Choose: ");

            try {
                switch (choice) {
                    case "1":
                        reportIncident(manager, coordinator);
                        break;
                    case "2":
                        viewAll(coordinator);
                        break;
                    case "3":
                        System.out.println(coordinator.viewIncident(
                                askText("Incident ID: ")));
                        break;
                    case "4":
                        registerTeam(coordinator);
                        break;
                    case "5":
                        assignTeam(manager, coordinator);
                        break;
                    case "6":
                        updateStatus(manager, coordinator);
                        break;
                    case "7":
                        generateReport(coordinator);
                        break;
                    case "8":
                        runConcurrencyDemo(manager);
                        break;
                    case "9":
                        runErrorDemo(manager);
                        break;
                    case "0":
                        running = false;
                        break;
                    default:
                        System.out.println("Please choose a number from the menu.");
                }

            } catch (RescueException e) {
                System.out.println("Rejected: " + e.getMessage());
                LOG.info("Rejected (" + e.getClass().getSimpleName()
                        + "): " + e.getMessage());

            } catch (IOException e) {
                System.out.println("File problem: " + e.getMessage());
                LOG.log(Level.SEVERE, "File problem", e);

            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Not allowed: " + e.getMessage());
                LOG.info("Not allowed: " + e.getMessage());

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                running = false;
            }
        }

        LOG.info("Application closed");
        System.out.println("Goodbye.");
    }

    // menu actions

    private static void reportIncident(
            IncidentManager manager, RescueCoordinator coordinator)
            throws RescueException, IOException {

        Reporter reporter;

        if (askInt("Who is reporting? 1 Member of the public  2 Rescue coordinator: ",
                1, 2) == 2) {
            reporter = coordinator;
        } else {
            reporter = new Reporter(
                    askText("Your name: "),
                    askText("Contact number: "),
                    manager);
        }

        String[] conditions = {
                "injured", "trapped", "displaced", "abandoned"
        };

        String condition = conditions[
                askInt("Condition: 1 Injured  2 Trapped  3 Displaced  4 Abandoned: ",
                        1, 4) - 1];

        String location = askText("Approximate location: ");
        boolean danger = askYesNo("Immediate danger? (y/n): ");

        RescueIncident incident = new RescueIncident(
                reporter, condition, location, danger);

        int count = askInt("Number of animals involved: ", 1, 50);

        for (int i = 1; i <= count; i++) {
            incident.addAnimal(askAnimal(i));
        }

        for (String item : split(askText(
                "Special requirements / equipment, separated by commas (blank for none): "))) {
            incident.addRequiredEquipment(new Equipment(item));
        }

        String id = reporter.reportIncident(incident);

        System.out.println("Incident recorded. ID: " + id
                + ", priority: " + incident.getPriorityCategory()
                + " (" + incident.getPriorityScore() + ")");
    }

    private static void viewAll(RescueCoordinator coordinator) {

        List<RescueIncident> all = coordinator.viewIncidents();

        if (all.isEmpty()) {
            System.out.println("There are no incidents.");
        }

        for (RescueIncident incident : all) {
            System.out.println(incident.getDetails());
        }
    }

    private static void registerTeam(RescueCoordinator coordinator)
            throws RescueException, IOException {

        String id = askText("Team ID (letters and digits): ");
        int max = askInt("Maximum simultaneous incidents (1-20): ", 1, 20);

        String status = askInt("Status: 1 Available  2 Unavailable: ", 1, 2) == 1
                ? "Available" : "Unavailable";

        RescueTeam team = new RescueTeam(id, max, status);

        for (String member : split(askText("Members, separated by commas: "))) {
            team.addMember(member);
        }

        for (String category : split(askText(
                "Animal categories (Bird, Reptile, Mammal), separated by commas: "))) {
            team.addAnimalCategory(category);
        }

        for (String skill : split(askText("Rescue skills, separated by commas: "))) {
            team.addRescueSkill(skill);
        }

        for (String equipment : split(askText("Equipment, separated by commas: "))) {
            team.addEquipment(new Equipment(equipment));
        }

        coordinator.registerTeam(team);

        System.out.println("Team " + team.getTeamId() + " registered.");
    }

    private static void assignTeam(
            IncidentManager manager, RescueCoordinator coordinator)
            throws RescueException, IOException {

        List<RescueIncident> pending = manager.getByStatus("Pending");

        if (pending.isEmpty()) {
            System.out.println("There are no pending incidents.");
            return;
        }

        System.out.println("Pending incidents (highest priority first):");

        for (RescueIncident incident : pending) {
            System.out.println("  " + incident.getDetails());
        }

        RescueIncident incident = manager.getIncident(
                askText("Incident ID to assign: "));

        if (incident == null) {
            System.out.println("Incident not found.");
            return;
        }

        List<RescueTeam> matches = coordinator.searchTeams(incident);

        if (matches.isEmpty()) {
            System.out.println("No suitable team is available. "
                    + "The incident stays Pending Assignment.");
            return;
        }

        System.out.println("Suitable teams (least busy first):");

        for (int i = 0; i < matches.size(); i++) {
            RescueTeam team = matches.get(i);

            System.out.println("  " + (i + 1) + ") " + team.getTeamId()
                    + " - workload " + team.getWorkload() + "/"
                    + team.getMaxIncidents()
                    + ", handles " + team.getAnimalCategories()
                    + ", skills " + team.getRescueSkills());
        }

        int pick = askInt("Choose a team (0 to cancel): ", 0, matches.size());

        if (pick == 0) {
            System.out.println("Cancelled. The incident stays Pending.");
            return;
        }

        coordinator.assign(incident, matches.get(pick - 1));

        System.out.println("Assigned: " + incident.getDetails());
    }

    private static void updateStatus(
            IncidentManager manager, RescueCoordinator coordinator)
            throws IOException {

        RescueIncident incident = manager.getIncident(
                askText("Incident ID: "));

        if (incident == null) {
            System.out.println("Incident not found.");
            return;
        }

        System.out.println("Current status: " + incident.getStatus());

        String status = askInt(
                "New status: 1 In Progress  2 Completed: ", 1, 2) == 1
                ? "In Progress" : "Completed";

        coordinator.updateStatus(incident, status);

        System.out.println("Updated: " + incident.getDetails());
    }

    private static void generateReport(RescueCoordinator coordinator)
            throws IOException {

        coordinator.generateReport();

        System.out.println("Report written to reports/rescue_report.txt:");

        for (String line : Files.readAllLines(
                Path.of("reports/rescue_report.txt"))) {
            System.out.println(line);
        }
    }

    // demonstrations

    private static void runConcurrencyDemo(IncidentManager manager)
            throws InterruptedException {

        ExecutorService pool = Executors.newFixedThreadPool(4);

        try {

            // 1. Generate unique incident IDs using multiple threads.

            Set<String> ids = ConcurrentHashMap.newKeySet();
            List<Callable<Void>> idTasks = new ArrayList<>();

            for (int i = 0; i < 1000; i++) {
                idTasks.add(() -> {
                    ids.add(manager.generateIncidentId());
                    return null;
                });
            }

            pool.invokeAll(idTasks);

            System.out.println("1) 1000 incoming reports on 4 threads -> unique IDs: "
                    + ids.size());

            // 2. Calculate incident priorities concurrently.

            PriorityCalculator calculator = new PriorityCalculator();
            Reporter demoReporter = new Reporter(
                    "Demo", "0770000000", manager);

            String[] conditions = {
                    "injured", "trapped", "displaced", "abandoned", "injured"
            };

            String[] places = {
                    "main road", "rooftop", "garden", "drain", "highway"
            };

            List<Callable<String>> priorityTasks = new ArrayList<>();

            for (int i = 0; i < conditions.length; i++) {

                RescueIncident demo = new RescueIncident(
                        demoReporter, conditions[i], places[i], i % 2 == 0);

                demo.addAnimal(i % 2 == 0
                        ? new Bird(false) : new Mammal("Large"));

                priorityTasks.add(() -> {
                    int score = calculator.calculatePriority(demo);

                    return String.format(
                            "%-9s at %-9s -> %2d %-8s [%s]",
                            demo.getCondition(),
                            demo.getLocation(),
                            score,
                            calculator.categorise(score),
                            Thread.currentThread().getName());
                });
            }

            System.out.println("2) Priorities calculated concurrently:");
            printResults(pool.invokeAll(priorityTasks));

            // 3. Search for suitable teams concurrently.

            List<Callable<String>> searchTasks = new ArrayList<>();

            for (RescueIncident incident : manager.getByStatus("Pending")) {

                searchTasks.add(() -> {

                    List<String> found = new ArrayList<>();

                    for (RescueTeam team : manager.findTeams(incident)) {
                        found.add(team.getTeamId());
                    }

                    return incident.getIncidentId() + " -> "
                            + (found.isEmpty()
                            ? "no suitable team (stays Pending)" : found)
                            + " [" + Thread.currentThread().getName() + "]";
                });
            }

            System.out.println("3) Team search for " + searchTasks.size()
                    + " pending incidents, concurrently:");

            printResults(pool.invokeAll(searchTasks));

            // 4. Test team capacity with multiple threads.

            RescueTeam team = new RescueTeam("DEMO", 3, "Available");

            AtomicInteger accepted = new AtomicInteger();
            AtomicInteger refused = new AtomicInteger();

            List<Callable<Void>> assignTasks = new ArrayList<>();

            for (int i = 0; i < 10; i++) {

                RescueIncident demo = new RescueIncident(
                        demoReporter, "injured", "park", false);

                assignTasks.add(() -> {

                    try {
                        team.addIncident(demo);
                        accepted.incrementAndGet();

                    } catch (TeamUnavailableException e) {
                        refused.incrementAndGet();
                    }

                    return null;
                });
            }

            pool.invokeAll(assignTasks);

            System.out.println("4) Team capacity 3, 10 threads: accepted "
                    + accepted + ", refused " + refused
                    + ", workload " + team.getWorkload()
                    + " (synchronized addIncident)");

        } finally {
            pool.shutdown();
        }
    }

    private static void printResults(List<Future<String>> results)
            throws InterruptedException {

        for (Future<String> result : results) {

            try {
                System.out.println("   " + result.get());

            } catch (ExecutionException e) {
                System.out.println("   failed: " + e.getCause().getMessage());
            }
        }
    }

    private static void runErrorDemo(IncidentManager manager) {

        Reporter reporter = new Reporter(
                "Demo Reporter", "0770000000", manager);

        // a) Invalid animal type

        try {
            askAnimal("fish", 1);

        } catch (InvalidAnimalTypeException e) {
            System.out.println("a) " + e.getMessage());
        }

        // b) Invalid priority information

        RescueIncident odd = new RescueIncident(
                reporter, "sleepy", "Park", false);

        odd.addAnimal(new Bird(true));

        try {
            new PriorityCalculator().calculatePriority(odd);

        } catch (InvalidPriorityException e) {
            System.out.println("b) " + e.getMessage());
        }

        // c) Missing location

        RescueIncident noPlace = new RescueIncident(
                reporter, "injured", "   ", false);

        noPlace.addAnimal(new Bird(true));

        try {
            manager.validateDetails(noPlace);

        } catch (RescueException e) {
            System.out.println("c) " + e.getMessage());
        }

        // d) Invalid team information

        try {
            manager.validateTeam(
                    new RescueTeam("T99", 0, "Available"));

        } catch (RescueException e) {
            System.out.println("d) " + e.getMessage());
        }

        // e) Duplicate incident IDs and f) Invalid CSV lines

        System.out.println("e) and f) Duplicate incident IDs and invalid CSV lines "
                + "are reported at start-up (see the 'Skipping ...' warnings "
                + "and logs/rescue.log).");

        // g) File read failure

        try {
            new CsvFileManager(
                    "data/missing.csv",
                    "data/missing.csv",
                    "reports/x.txt").loadTeams();

        } catch (IOException e) {
            System.out.println("g) File could not be read: " + e.getMessage());
        }

        // h) Assigning an unavailable team

        RescueTeam full = new RescueTeam("DEMO2", 1, "Available");
        full.addAnimalCategory("Bird");

        try {
            full.addIncident(
                    new RescueIncident(reporter, "injured", "park", false));

        } catch (TeamUnavailableException e) {
            System.out.println("unexpected: " + e.getMessage());
        }

        RescueIncident plain = new RescueIncident(
                reporter, "injured", "park", false);

        plain.addAnimal(new Bird(true));
        plain.setStatus("Pending");

        try {
            manager.assign(plain, full);

        } catch (RescueException | IOException e) {
            System.out.println("h) " + e.getMessage());
        }

        // i) Team without the required equipment

        RescueTeam noLadder = new RescueTeam("DEMO1", 2, "Available");
        noLadder.addAnimalCategory("Bird");

        RescueIncident needsLadder = new RescueIncident(
                reporter, "trapped", "tree", false);

        needsLadder.addAnimal(new Bird(true));
        needsLadder.addRequiredEquipment(new Equipment("Ladder"));
        needsLadder.setStatus("Pending");

        try {
            manager.assign(needsLadder, noLadder);

        } catch (RescueException | IOException e) {
            System.out.println("i) " + e.getMessage());
        }
    }

    // input helpers (validation)

    private static Animal askAnimal(int number) {

        while (true) {

            try {
                return askAnimal(
                        askText("Animal " + number
                                + " type (bird/reptile/mammal): "),
                        number);

            } catch (InvalidAnimalTypeException e) {
                System.out.println(e.getMessage()
                        + ". Please enter bird, reptile or mammal.");
            }
        }
    }

    private static Animal askAnimal(String type, int number)
            throws InvalidAnimalTypeException {

        switch (type.trim().toLowerCase()) {

            case "bird":
                return new Bird(askYesNo(
                        "  Can animal " + number + " fly? (y/n): "));

            case "reptile":
                return new Reptile(askYesNo(
                        "  Is animal " + number + " venomous? (y/n): "));

            case "mammal":
                String[] sizes = {"Small", "Medium", "Large"};

                return new Mammal(sizes[
                        askInt("  Size: 1 Small  2 Medium  3 Large: ",
                                1, 3) - 1]);

            default:
                throw new InvalidAnimalTypeException(type);
        }
    }

    private static String askText(String prompt) {

        System.out.print(prompt);

        if (!IN.hasNextLine()) {
            System.out.println("\nInput closed. Goodbye.");
            System.exit(0);
        }

        return IN.nextLine().trim();
    }

    private static int askInt(String prompt, int min, int max) {

        while (true) {

            String text = askText(prompt);

            try {
                int value = Integer.parseInt(text);

                if (value >= min && value <= max) {
                    return value;
                }

            } catch (NumberFormatException e) {
                // Invalid number. Ask again.
            }

            System.out.println("Please enter a number from "
                    + min + " to " + max + ".");
        }
    }

    private static boolean askYesNo(String prompt) {

        while (true) {

            String text = askText(prompt).toLowerCase();

            if (text.equals("y") || text.equals("yes")) {
                return true;
            }

            if (text.equals("n") || text.equals("no")) {
                return false;
            }

            System.out.println("Please answer y or n.");
        }
    }

    private static List<String> split(String text) {

        List<String> parts = new ArrayList<>();

        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                parts.add(part.trim());
            }
        }

        return parts;
    }
}
