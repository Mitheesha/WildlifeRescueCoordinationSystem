import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import exception.TeamUnavailableException;
import model.Bird;
import model.RescueIncident;
import model.RescueTeam;
import people.Reporter;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;

class ConcurrencyTest {
    private final Reporter reporter = new Reporter("Test", "0771234567", null);

    @Test
    void teamNeverTakesMoreIncidentsThanItsCapacity() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        try {
            for (int round = 0; round < 50; round++) {
                RescueTeam team = new RescueTeam("T1", 3, "Available");
                AtomicInteger accepted = new AtomicInteger();
                CountDownLatch startTogether = new CountDownLatch(1);
                List<Future<?>> results = new ArrayList<>();
                for (int i = 0; i < 10; i++) {
                    RescueIncident incident = new RescueIncident(reporter, "injured", "Park", false);
                    results.add(pool.submit(() -> {
                        startTogether.await();
                        try {
                            team.addIncident(incident);
                            accepted.incrementAndGet();
                        } catch (TeamUnavailableException e) {
                            // expected for 7 of the 10 threads
                        }
                        return null;
                    }));
                }
                startTogether.countDown();
                for (Future<?> result : results) {
                    result.get();
                }
                assertEquals(3, accepted.get());
                assertEquals(3, team.getWorkload());
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void incidentIdsStayUniqueAcrossThreads() throws Exception {
        IncidentManager manager = new IncidentManager(new PriorityCalculator(), new TeamMatcher());
        Set<String> ids = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int i = 0; i < 4000; i++) {
                tasks.add(() -> {
                    ids.add(manager.generateIncidentId());
                    return null;
                });
            }
            pool.invokeAll(tasks);
        } finally {
            pool.shutdown();
        }
        assertEquals(4000, ids.size());
    }

    @Test
    void prioritiesCalculatedInParallelMatchSequentialResults() throws Exception {
        PriorityCalculator calculator = new PriorityCalculator();
        String[] conditions = {"injured", "trapped", "displaced", "abandoned"};
        List<RescueIncident> incidents = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            RescueIncident incident = new RescueIncident(reporter, conditions[i % 4], i % 2 == 0 ? "Road" : "Garden", i % 3 == 0);
            incident.addAnimal(new Bird(i % 2 == 0));
            incidents.add(incident);
        }
        List<Integer> sequential = new ArrayList<>();
        for (RescueIncident incident : incidents) {
            sequential.add(calculator.calculatePriority(incident));
        }

        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Integer> parallel = new ArrayList<>();
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (RescueIncident incident : incidents) {
                tasks.add(() -> calculator.calculatePriority(incident));
            }
            for (Future<Integer> result : pool.invokeAll(tasks)) {
                parallel.add(result.get());
            }
        } finally {
            pool.shutdown();
        }
        assertEquals(sequential, parallel);
    }
}
