package com.seleon.flightscanner.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Airport IATA code to city name, read from the bundled airport list. Providers do not always
 * return city names (Wizz Air returns only station codes), so the web layer looks them up.
 */
public class AirportCities {

    private static final String RESOURCE = "/airports/active_airports.json";

    // Airports used by providers that are missing from the bundled list.
    private static final Map<String, String> EXTRA_CITIES = Map.of(
            "BIO", "Bilbao",
            "DTM", "Dortmund",
            "HRG", "Hurghada",
            "KEF", "Reykjavik",
            "RMO", "Chisinau");

    private final Map<String, String> cityByCode;

    public AirportCities() {
        this(load());
    }

    AirportCities(Map<String, String> cityByCode) {
        Map<String, String> all = new HashMap<>(cityByCode);
        all.putAll(EXTRA_CITIES);
        this.cityByCode = Map.copyOf(all);
    }

    /** @return the city name for the airport code, or null when the code is unknown. */
    public String cityOf(String airportCode) {
        return airportCode == null ? null : cityByCode.get(airportCode);
    }

    private static Map<String, String> load() {
        try (InputStream in = AirportCities.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            Map<String, String> cities = new HashMap<>();
            for (JsonNode airport : new ObjectMapper().readTree(in)) {
                String code = airport.path("code").asText(null);
                String city = airport.path("city").path("name").asText(null);
                if (code != null && city != null) {
                    cities.put(code, city);
                }
            }
            return cities;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read " + RESOURCE, e);
        }
    }
}
