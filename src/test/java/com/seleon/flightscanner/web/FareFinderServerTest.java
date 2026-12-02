package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FareFinderServerTest {

    private final HttpClient client = HttpClient.newHttpClient();
    private FareFinderServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    private FareFinderServer start(FareFinderService service) throws IOException {
        server = new FareFinderServer(0, service);
        server.start();
        return server;
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + server.port() + path))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private FareFinderService serviceWith(FakeFareSource ryanAir) {
        return new FareFinderService(ryanAir, new RyanAirSnapshotStore(Path.of("src/test/resources")));
    }

    private FareFinderService serviceWith(FakeFareSource ryanAir, FakeFareSource wizzAir) {
        return new FareFinderService(ryanAir, new RyanAirSnapshotStore(Path.of("src/test/resources")),
                duration -> wizzAir);
    }

    @Test
    void pageResponseContainsCommonAndRyanAirBlocks() throws Exception {
        start(serviceWith(new FakeFareSource("RyanAir", List.of())));

        HttpResponse<String> response = get("/");

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("text/html"));
        assertTrue(response.body().contains("data-block=\"common\""), "common block present");
        assertTrue(response.body().contains("data-block=\"ryanair\""), "ryanair block present");
        assertTrue(response.body().contains("data-block=\"wizzair\""), "wizzair block present");
    }

    @Test
    void wizzSearchRunsOnlyTheWizzProviderAndReturnsItsFares() throws Exception {
        Fare fare = new Fare("Wizz Air", "WRO", "BCN",
                LocalDateTime.parse("2026-03-05T06:15:00"), LocalDateTime.parse("2026-03-19T10:10:00"),
                new BigDecimal("1778"), "PLN", null);
        FakeFareSource ryanAir = new FakeFareSource("RyanAir", List.of());
        FakeFareSource wizzAir = new FakeFareSource("Wizz Air", List.of(fare));
        start(serviceWith(ryanAir, wizzAir));

        HttpResponse<String> response = get(
                "/api/wizzair/search?origin=WRO&periodFrom=2026-03&periodTo=2026-05&tripDuration=WEEKEND");

        assertEquals(200, response.statusCode());
        assertEquals(1, wizzAir.searchCalls);
        assertEquals(0, ryanAir.searchCalls, "RyanAir must not run on a Wizz search");
        assertTrue(response.body().contains("\"sourceName\":\"Wizz Air\""));
        assertTrue(response.body().contains("\"destination\":\"BCN\""));
        assertTrue(response.body().contains("\"destinationCity\":\"Barcelona\""));
    }

    @Test
    void searchRunsOnlyTheRyanAirProviderAndReturnsItsFares() throws Exception {
        Fare fare = new Fare("RyanAir", "WRO", "BCN",
                LocalDateTime.parse("2026-12-18T07:10:00"), null,
                new BigDecimal("189.98"), "PLN", "FR123");
        FakeFareSource ryanAir = new FakeFareSource("RyanAir", List.of(fare));
        start(serviceWith(ryanAir));

        HttpResponse<String> response = get(
                "/api/ryanair/search?origin=WRO&periodFrom=2026-12&periodTo=2026-12&holidayType=BEACH");

        assertEquals(200, response.statusCode());
        assertEquals(1, ryanAir.searchCalls);
        assertTrue(response.body().contains("\"sourceName\":\"RyanAir\""));
        assertTrue(response.body().contains("\"flightId\":\"FR123\""));
        assertTrue(response.body().contains("\"destinationCity\":\"Barcelona\""));
    }

    @Test
    void providerErrorReturnsBadGatewayWithAMessage() throws Exception {
        FakeFareSource ryanAir = new FakeFareSource("RyanAir", List.of(),
                new IllegalStateException("RyanAir returned HTTP 503"));
        start(serviceWith(ryanAir));

        HttpResponse<String> response = get(
                "/api/ryanair/search?origin=WRO&periodFrom=2026-12&periodTo=2026-12&holidayType=BEACH");

        assertEquals(502, response.statusCode());
        assertTrue(response.body().contains("RyanAir returned HTTP 503"));
    }

    @Test
    void invalidRequestReturnsBadRequest() throws Exception {
        start(serviceWith(new FakeFareSource("RyanAir", List.of())));

        // Missing origin -> mapper rejects before the provider is called.
        HttpResponse<String> response = get("/api/ryanair/search?periodFrom=2026-12&periodTo=2026-12");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("error"));
    }
}
