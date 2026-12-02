package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.utils.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal embedded web server for the fare finder, built on {@code com.sun.net.httpserver}
 * (no new dependencies). Serves one static page and the per-provider JSON endpoints: the last
 * RyanAir snapshot on open, a RyanAir live search on refresh, and a Wizz Air live search. Each
 * provider is searched on its own; results are never mixed.
 */
public class FareFinderServer {

    private static final String PAGE_RESOURCE = "/web/index.html";

    private final HttpServer server;
    private final FareFinderService service;
    private final AirportCities cities = new AirportCities();

    public FareFinderServer(int port, FareFinderService service) throws IOException {
        this.service = service;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/", this::handlePage);
        this.server.createContext("/api/ryanair/snapshot", this::handleSnapshot);
        this.server.createContext("/api/ryanair/search", this::handleSearch);
        this.server.createContext("/api/wizzair/search", this::handleWizzSearch);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    private void handlePage(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            if (!path.equals("/") && !path.equals("/index.html")) {
                sendText(exchange, 404, "text/plain; charset=utf-8", "Not found");
                return;
            }
            byte[] page = readPage();
            if (page == null) {
                sendText(exchange, 500, "text/plain; charset=utf-8", "Page resource missing");
                return;
            }
            sendBytes(exchange, 200, "text/html; charset=utf-8", page);
        }
    }

    private void handleSnapshot(HttpExchange exchange) throws IOException {
        handleFares(exchange, service::ryanAirSnapshot);
    }

    private void handleSearch(HttpExchange exchange) throws IOException {
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
        handleFares(exchange, () -> service.ryanAirSearch(query));
    }

    private void handleWizzSearch(HttpExchange exchange) throws IOException {
        Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
        handleFares(exchange, () -> service.wizzAirSearch(query));
    }

    private void handleFares(HttpExchange exchange, FareSupplier supplier) throws IOException {
        try (exchange) {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, 405, error("Method not allowed"));
                return;
            }
            try {
                List<Fare> fares = supplier.get();
                sendJson(exchange, 200, JsonUtil.objectToJson(FareRow.fromFares(fares, cities)));
            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, error(e.getMessage()));
            } catch (RuntimeException e) {
                // Provider error or no response: keep the page usable with a clear message.
                sendJson(exchange, 502, error(e.getMessage()));
            }
        }
    }

    private static byte[] readPage() throws IOException {
        try (InputStream in = FareFinderServer.class.getResourceAsStream(PAGE_RESOURCE)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            if (pair.isBlank()) {
                continue;
            }
            int eq = pair.indexOf('=');
            if (eq < 0) {
                params.put(decode(pair), "");
            } else {
                params.put(decode(pair.substring(0, eq)), decode(pair.substring(eq + 1)));
            }
        }
        return params;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String error(String message) {
        return JsonUtil.objectToJson(Map.of("error", message == null ? "Unknown error" : message));
    }

    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        sendText(exchange, status, "application/json; charset=utf-8", body);
    }

    private static void sendText(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        sendBytes(exchange, status, contentType, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    @FunctionalInterface
    private interface FareSupplier {
        List<Fare> get();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        FareFinderServer server = new FareFinderServer(port, new FareFinderService());
        server.start();
        System.out.println("Fare finder running at http://localhost:" + server.port());
    }
}
