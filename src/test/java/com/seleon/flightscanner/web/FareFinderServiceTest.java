package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.nearbyairports.IataCode;
import com.seleon.flightscanner.wizzair.TripDuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FareFinderServiceTest {

    private static final Path SNAPSHOT_SAMPLE = Path.of("src/test/resources/ryan_air_KRK_ONE_WAY_001.json");

    // A build-local temp dir (target/ is always writable), independent of the system temp.
    private Path dir;

    @BeforeEach
    void createDir() throws IOException {
        dir = Files.createTempDirectory(Files.createDirectories(Path.of("target", "snapshot-tests")), "run-");
    }

    @AfterEach
    void removeDir() throws IOException {
        if (dir != null && Files.exists(dir)) {
            try (var paths = Files.walk(dir)) {
                paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    private Map<String, String> validForm() {
        return Map.of(
                "origin", "WRO",
                "periodFrom", "2026-12",
                "periodTo", "2026-12",
                "holidayType", "BEACH");
    }

    @Test
    void ryanAirSnapshotReturnsNormalizedFaresFromLatestSnapshotFile() throws IOException {
        Files.copy(SNAPSHOT_SAMPLE, dir.resolve("ryan_air_KRK_ONE_WAY_001.json"));
        FareFinderService service = new FareFinderService(
                new FakeFareSource("RyanAir", List.of()),
                new RyanAirSnapshotStore(dir));

        List<Fare> fares = service.ryanAirSnapshot();

        assertFalse(fares.isEmpty());
        assertTrue(fares.stream().allMatch(f -> "RyanAir".equals(f.sourceName())));
    }

    @Test
    void ryanAirSnapshotIsEmptyWhenNoSnapshotExists() {
        FareFinderService service = new FareFinderService(
                new FakeFareSource("RyanAir", List.of()),
                new RyanAirSnapshotStore(dir));

        assertTrue(service.ryanAirSnapshot().isEmpty());
    }

    @Test
    void ryanAirSearchDelegatesToTheRyanAirSourceAndReturnsItsFares() {
        Fare fare = new Fare("RyanAir", "WRO", "BCN",
                LocalDateTime.parse("2026-12-18T07:10:00"), null,
                new BigDecimal("189.98"), "PLN", "FR123");
        FakeFareSource ryanAir = new FakeFareSource("RyanAir", List.of(fare));
        FareFinderService service = new FareFinderService(ryanAir, new RyanAirSnapshotStore(Path.of("src/test/resources")));

        List<Fare> result = service.ryanAirSearch(validForm());

        assertEquals(1, ryanAir.searchCalls);
        assertEquals(IataCode.WRO, ryanAir.lastRequest.getOrigin());
        assertEquals(1, result.size());
        assertSame(fare, result.get(0));
    }

    @Test
    void wizzAirSearchUsesTheParsedDurationAndRunsOnlyTheWizzSource() {
        Fare fare = new Fare("Wizz Air", "WRO", "BCN",
                LocalDateTime.parse("2026-03-05T06:15:00"), LocalDateTime.parse("2026-03-19T10:10:00"),
                new BigDecimal("1778"), "PLN", null);
        FakeFareSource wizzAir = new FakeFareSource("Wizz Air", List.of(fare));
        FakeFareSource ryanAir = new FakeFareSource("RyanAir", List.of());
        TripDuration[] captured = new TripDuration[1];
        FareFinderService service = new FareFinderService(
                ryanAir,
                new RyanAirSnapshotStore(Path.of("src/test/resources")),
                duration -> {
                    captured[0] = duration;
                    return wizzAir;
                });

        Map<String, String> form = Map.of(
                "origin", "WRO",
                "periodFrom", "2026-03",
                "periodTo", "2026-05",
                "tripDuration", "WEEKEND");
        List<Fare> result = service.wizzAirSearch(form);

        assertEquals(TripDuration.WEEKEND, captured[0]);
        assertEquals(1, wizzAir.searchCalls);
        assertEquals(0, ryanAir.searchCalls, "RyanAir must not run on a Wizz search");
        assertEquals(IataCode.WRO, wizzAir.lastRequest.getOrigin());
        assertEquals(1, result.size());
        assertSame(fare, result.get(0));
    }
}
