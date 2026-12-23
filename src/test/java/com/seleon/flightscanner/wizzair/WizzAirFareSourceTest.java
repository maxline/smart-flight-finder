package com.seleon.flightscanner.wizzair;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.TripType;
import com.seleon.flightscanner.nearbyairports.IataCode;
import com.seleon.flightscanner.utils.FilesUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WizzAirFareSourceTest {

    private FareSearchRequest.FareSearchRequestBuilder request() {
        return FareSearchRequest.builder()
                .origin(IataCode.WRO)
                .outboundFrom(LocalDate.parse("2026-03-01"))
                .outboundTo(LocalDate.parse("2026-05-31"))
                .tripType(TripType.ROUND_TRIP)
                .currency("PLN");
    }

    @Test
    void buildsFareFinderParametersFromTheFormRequest() {
        WizzAirFareSource source = new WizzAirFareSource(TripDuration.WEEKEND);

        WizzSearchParameters parameters = source.toSearchParameters(request().build());

        assertEquals(List.of("WRO"), parameters.getDepartureStations());
        assertNull(parameters.getArrivalStations(), "no direction: any destination");
        assertEquals(List.of("2026-03", "2026-04", "2026-05"), parameters.getStdPlan());
        assertEquals(TripDuration.WEEKEND, parameters.getTripDuration());
        assertTrue(parameters.isReturnFlight(), "Wizz fare finder is round trip only");
        assertEquals(1, parameters.getPax());
        assertEquals(DateFilterType.FLEXIBLE, parameters.getDateFilterType());
        assertNull(parameters.getDepartureDate());
        assertNull(parameters.getReturnDate());
    }

    @Test
    void periodIsTranslatedToWholeMonthsIncludingPartialOnes() {
        List<String> months = WizzAirFareSource.monthsBetween(
                LocalDate.parse("2026-03-15"), LocalDate.parse("2026-05-02"));

        assertEquals(List.of("2026-03", "2026-04", "2026-05"), months);
    }

    @Test
    void payloadMatchesTheLiveRequestFormat() {
        WizzAirFareSource source = new WizzAirFareSource(TripDuration.WEEKEND);
        WizzSearchParameters parameters = source.toSearchParameters(
                request()
                        .outboundFrom(LocalDate.parse("2026-03-01"))
                        .outboundTo(LocalDate.parse("2026-03-31"))
                        .build());

        String payload = WizzAirFareSource.toPayload(parameters);

        assertEquals(
                "{\"arrivalStations\":null,\"departureStations\":[\"WRO\"],\"tripDuration\":\"weekend\","
                        + "\"isReturnFlight\":true,\"stdPlan\":[\"2026-03\"],\"pax\":1,"
                        + "\"dateFilterType\":\"Flexible\",\"departureDate\":null,\"returnDate\":null}",
                payload);
    }

    @Test
    void defaultsToAnytimeDuration() {
        WizzSearchParameters parameters = new WizzAirFareSource().toSearchParameters(request().build());

        assertEquals(TripDuration.ANYTIME, parameters.getTripDuration());
    }

    @Test
    void missingOriginIsRejected() {
        FareSearchRequest noOrigin = request().origin(null).build();

        assertThrows(IllegalArgumentException.class,
                () -> new WizzAirFareSource().toSearchParameters(noOrigin));
    }

    @Test
    void normalizesRoundTripResponseIntoCommonFares() {
        String json = FilesUtil.load("src/test/resources/", "wizz_air_WRO_ROUND_001.json");

        List<Fare> fares = new WizzAirFareSource().normalize(json);

        assertEquals(5, fares.size());
        Fare first = fares.get(0);
        assertEquals("Wizz Air", first.sourceName());
        assertEquals("WRO", first.origin());
        assertEquals("BCN", first.destination());
        assertEquals(LocalDateTime.parse("2026-03-05T06:15:00"), first.outboundDate());
        assertEquals(LocalDateTime.parse("2026-03-19T10:10:00"), first.inboundDate());
        assertEquals(0, first.price().compareTo(new BigDecimal("1778")), "total of outbound and inbound");
        assertEquals("PLN", first.currency());
        assertNull(first.flightId());
    }

    @Test
    void normalizesOneWayResponseWithNullInboundDate() {
        String json = FilesUtil.load("src/test/resources/", "wizz_air_WRO_ONE_WAY_001.json");

        List<Fare> fares = new WizzAirFareSource().normalize(json);

        assertEquals(17, fares.size());
        Fare first = fares.get(0);
        assertEquals("Wizz Air", first.sourceName());
        assertEquals("WRO", first.origin());
        assertEquals("AGP", first.destination());
        assertEquals(LocalDateTime.parse("2026-03-09T06:15:00"), first.outboundDate());
        assertNull(first.inboundDate());
        assertEquals(0, first.price().compareTo(new BigDecimal("199")));
    }
}
