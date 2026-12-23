package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.TripType;
import com.seleon.flightscanner.nearbyairports.IataCode;
import com.seleon.flightscanner.wizzair.TripDuration;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WizzAirRequestMapperTest {

    private Map<String, String> baseForm() {
        Map<String, String> form = new HashMap<>();
        form.put("origin", "WRO");
        form.put("periodFrom", "2026-03");
        form.put("periodTo", "2026-05");
        form.put("tripDuration", "WEEKEND");
        return form;
    }

    @Test
    void mapsOriginPeriodAndForcesRoundTrip() {
        FareSearchRequest request = WizzAirRequestMapper.toRequest(baseForm());

        assertEquals(IataCode.WRO, request.getOrigin());
        assertEquals(LocalDate.parse("2026-03-01"), request.getOutboundFrom());
        assertEquals(LocalDate.parse("2026-05-31"), request.getOutboundTo());
        assertEquals(TripType.ROUND_TRIP, request.getTripType());
        assertEquals(1, request.getPassengers());
        assertEquals("PLN", request.getCurrency());
    }

    @Test
    void parsesWeekendDuration() {
        assertEquals(TripDuration.WEEKEND, WizzAirRequestMapper.parseTripDuration(baseForm()));
    }

    @Test
    void defaultsDurationToAnytimeWhenAbsent() {
        Map<String, String> form = baseForm();
        form.remove("tripDuration");

        assertEquals(TripDuration.ANYTIME, WizzAirRequestMapper.parseTripDuration(form));
    }

    @Test
    void rejectsDurationsOtherThanAnytimeOrWeekend() {
        Map<String, String> form = baseForm();
        form.put("tripDuration", "ONE_WEEK");

        assertThrows(IllegalArgumentException.class, () -> WizzAirRequestMapper.parseTripDuration(form));
    }

    @Test
    void rejectsUnknownDuration() {
        Map<String, String> form = baseForm();
        form.put("tripDuration", "whatever");

        assertThrows(IllegalArgumentException.class, () -> WizzAirRequestMapper.parseTripDuration(form));
    }

    @Test
    void missingOriginIsRejected() {
        Map<String, String> form = baseForm();
        form.remove("origin");

        assertThrows(IllegalArgumentException.class, () -> WizzAirRequestMapper.toRequest(form));
    }

    @Test
    void missingPeriodIsRejected() {
        Map<String, String> form = baseForm();
        form.remove("periodTo");

        assertThrows(IllegalArgumentException.class, () -> WizzAirRequestMapper.toRequest(form));
    }
}
