package com.seleon.flightscanner.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AirportCitiesTest {

    private final AirportCities cities = new AirportCities();

    @Test
    void knownAirportCodeMapsToCityName() {
        assertEquals("Krakow", cities.cityOf("KRK"));
        assertEquals("Malaga", cities.cityOf("AGP"));
    }

    @Test
    void wizzDestinationsMissingFromTheBundledListAreMapped() {
        assertEquals("Bilbao", cities.cityOf("BIO"));
        assertEquals("Dortmund", cities.cityOf("DTM"));
        assertEquals("Hurghada", cities.cityOf("HRG"));
        assertEquals("Reykjavik", cities.cityOf("KEF"));
        assertEquals("Chisinau", cities.cityOf("RMO"));
    }

    @Test
    void unknownOrMissingCodeReturnsNull() {
        assertNull(cities.cityOf("XYZ"));
        assertNull(cities.cityOf(null));
    }
}
