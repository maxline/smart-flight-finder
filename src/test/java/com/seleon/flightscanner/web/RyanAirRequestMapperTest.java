package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.HolidayType;
import com.seleon.flightscanner.common.TripType;
import com.seleon.flightscanner.nearbyairports.IataCode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RyanAirRequestMapperTest {

    private Map<String, String> baseForm() {
        Map<String, String> form = new HashMap<>();
        form.put("origin", "WRO");
        form.put("periodFrom", "2026-12");
        form.put("periodTo", "2027-02");
        form.put("tripType", "ONE_WAY");
        form.put("holidayType", "BEACH");
        return form;
    }

    @Test
    void exactDateOffTranslatesPeriodToWholeMonths() {
        // Exact date absent -> off by default: each month from its first to its last day.
        FareSearchRequest request = RyanAirRequestMapper.toRequest(baseForm());

        assertEquals(LocalDate.parse("2026-12-01"), request.getOutboundFrom());
        assertEquals(LocalDate.parse("2027-02-28"), request.getOutboundTo());
    }

    @Test
    void exactDateOnUsesExactDates() {
        Map<String, String> form = baseForm();
        form.put("exactDate", "true");
        form.put("exactFrom", "2026-12-05");
        form.put("exactTo", "2026-12-20");

        FareSearchRequest request = RyanAirRequestMapper.toRequest(form);

        assertEquals(LocalDate.parse("2026-12-05"), request.getOutboundFrom());
        assertEquals(LocalDate.parse("2026-12-20"), request.getOutboundTo());
    }

    @Test
    void mapsOriginTripTypeAndHolidayType() {
        Map<String, String> form = baseForm();
        form.put("tripType", "ROUND_TRIP");
        form.put("holidayType", "CITY_BREAK");

        FareSearchRequest request = RyanAirRequestMapper.toRequest(form);

        assertEquals(IataCode.WRO, request.getOrigin());
        assertEquals(TripType.ROUND_TRIP, request.getTripType());
        assertEquals(HolidayType.CITY_BREAK, request.getHolidayType());
    }

    @Test
    void parsesDaysTimesAndMaxPrice() {
        Map<String, String> form = baseForm();
        form.put("days", "FRIDAY,SATURDAY,SUNDAY");
        form.put("timeFrom", "05:45");
        form.put("timeTo", "13:00");
        form.put("maxPrice", "300");

        FareSearchRequest request = RyanAirRequestMapper.toRequest(form);

        assertEquals(Set.of(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), request.getDaysOfWeek());
        assertEquals(LocalTime.of(5, 45), request.getDepartureTimeFrom());
        assertEquals(LocalTime.of(13, 0), request.getDepartureTimeTo());
        assertEquals(new BigDecimal("300"), request.getMaxPrice());
    }

    @Test
    void defaultsTripTypeToOneWayAndCurrencyToPln() {
        Map<String, String> form = baseForm();
        form.remove("tripType");

        FareSearchRequest request = RyanAirRequestMapper.toRequest(form);

        assertEquals(TripType.ONE_WAY, request.getTripType());
        assertEquals("PLN", request.getCurrency());
    }

    @Test
    void blankHolidayTypeIsLeftUnsetSoTheAdapterCanReject() {
        Map<String, String> form = baseForm();
        form.put("holidayType", "");

        FareSearchRequest request = RyanAirRequestMapper.toRequest(form);

        assertNull(request.getHolidayType());
    }

    @Test
    void missingOriginIsRejected() {
        Map<String, String> form = baseForm();
        form.remove("origin");

        assertThrows(IllegalArgumentException.class, () -> RyanAirRequestMapper.toRequest(form));
    }

    @Test
    void missingPeriodIsRejectedWhenExactDateOff() {
        Map<String, String> form = baseForm();
        form.remove("periodTo");

        assertThrows(IllegalArgumentException.class, () -> RyanAirRequestMapper.toRequest(form));
    }
}
