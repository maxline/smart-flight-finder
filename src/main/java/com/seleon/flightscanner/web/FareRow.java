package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * JSON view of a {@link Fare} for the page: the same fields plus the destination city name,
 * so the page can show "KRK - Krakow".
 */
public record FareRow(
        String sourceName,
        String origin,
        String destination,
        String destinationCity,
        LocalDateTime outboundDate,
        LocalDateTime inboundDate,
        BigDecimal price,
        String currency,
        String flightId
) {

    static List<FareRow> fromFares(List<Fare> fares, AirportCities cities) {
        return fares.stream()
                .map(f -> new FareRow(f.sourceName(), f.origin(), f.destination(),
                        cities.cityOf(f.destination()), f.outboundDate(), f.inboundDate(),
                        f.price(), f.currency(), f.flightId()))
                .toList();
    }
}
