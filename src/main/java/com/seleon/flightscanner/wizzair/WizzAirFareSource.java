package com.seleon.flightscanner.wizzair;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.FareSource;
import com.seleon.flightscanner.utils.JsonUtil;
import com.seleon.flightscanner.wizzair.dto.WizzAirFlightItem;
import com.seleon.flightscanner.wizzair.dto.WizzAirResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Wizz Air adapter: maps the common {@link FareSearchRequest} to the Wizz fare finder endpoint
 * ({@code SmartSearchCheapFlightsV2}) and normalizes the response into common {@link Fare} objects.
 * <p>
 * The fare finder searches a whole period for the best offers to any destination:
 * {@code arrivalStations} is always {@code null} (any direction) and the trip is round trip.
 * The period is translated into the list of months it touches; partial months are taken whole.
 * The trip duration ({@code anytime} or {@code weekend}) is a Wizz-specific filter.
 */
public class WizzAirFareSource implements FareSource {

    private static final String NAME = "Wizz Air";

    // The versioned path changes over time; a stale version returns HTTP 404.
    private static final String ENDPOINT = "https://be.wizzair.com/29.33.0/Api/search/SmartSearchCheapFlightsV2";

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    private static final int PAX = 1;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final TripDuration tripDuration;

    public WizzAirFareSource() {
        this(TripDuration.ANYTIME);
    }

    public WizzAirFareSource(TripDuration tripDuration) {
        this.tripDuration = tripDuration;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Fare> search(FareSearchRequest request) {
        String payload = toPayload(toSearchParameters(request));
        try {
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(new URI(ENDPOINT))
                    .header("accept", "application/json, text/plain, */*")
                    .header("accept-language", "en-US,en;q=0.9")
                    .header("content-type", "application/json")
                    .header("origin", "https://www.wizzair.com")
                    .header("referer", "https://www.wizzair.com/en-gb/flights/fare-finder")
                    .header("user-agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Wizz Air returned HTTP " + response.statusCode());
            }
            return normalize(response.body());
        } catch (URISyntaxException | IOException e) {
            throw new IllegalStateException("Wizz Air fare search failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Wizz Air fare search interrupted", e);
        }
    }

    /**
     * Translates the common request into Wizz fare finder parameters. The direction is dropped
     * ({@code arrivalStations = null}) and the trip is always round trip (Q27).
     */
    WizzSearchParameters toSearchParameters(FareSearchRequest request) {
        if (request.getOrigin() == null) {
            throw new IllegalArgumentException("Wizz Air requires an origin");
        }
        return WizzSearchParameters.builder()
                .departureStations(List.of(request.getOrigin().name()))
                .arrivalStations(null)
                .stdPlan(monthsBetween(request.getOutboundFrom(), request.getOutboundTo()))
                .tripDuration(tripDuration)
                .isReturnFlight(true)
                .pax(PAX)
                .dateFilterType(DateFilterType.FLEXIBLE)
                .departureDate(null)
                .returnDate(null)
                .build();
    }

    /**
     * Builds the JSON payload in the shape the live endpoint expects, including the {@code null}
     * fields it requires. Enums are written as their API string values ({@code anytime},
     * {@code Flexible}).
     */
    static String toPayload(WizzSearchParameters parameters) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("arrivalStations", parameters.getArrivalStations());
        body.put("departureStations", parameters.getDepartureStations());
        body.put("tripDuration", parameters.getTripDuration().getValue());
        body.put("isReturnFlight", parameters.isReturnFlight());
        body.put("stdPlan", parameters.getStdPlan());
        body.put("pax", parameters.getPax());
        body.put("dateFilterType", parameters.getDateFilterType().getValue());
        body.put("departureDate", parameters.getDepartureDate());
        body.put("returnDate", parameters.getReturnDate());
        return JsonUtil.objectToJson(body);
    }

    /**
     * The list of months (as {@code yyyy-MM}) the period touches. Partial months are taken whole (Q28).
     */
    static List<String> monthsBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Wizz Air requires an outbound period");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("Period end is before period start");
        }
        List<String> months = new ArrayList<>();
        YearMonth current = YearMonth.from(from);
        YearMonth last = YearMonth.from(to);
        while (!current.isAfter(last)) {
            months.add(current.format(MONTH));
            current = current.plusMonths(1);
        }
        return months;
    }

    /** Normalizes a raw Wizz fare finder response into common Fares. */
    public List<Fare> normalize(String responseBody) {
        return toFares(JsonUtil.jsonToObject(responseBody, WizzAirResponse.class));
    }

    static List<Fare> toFares(WizzAirResponse response) {
        List<Fare> fares = new ArrayList<>();
        if (response == null || response.getItems() == null) {
            return fares;
        }
        for (WizzAirFlightItem item : response.getItems()) {
            // Item-level fields describe the outbound leg; regularPrice is the total trip price.
            LocalDateTime inboundDate = item.getInboundFlight() != null
                    ? LocalDateTime.parse(item.getInboundFlight().getStd())
                    : null;
            BigDecimal price = item.getRegularPrice() != null ? item.getRegularPrice().getAmount() : null;
            String currency = item.getCurrencyCode() != null
                    ? item.getCurrencyCode()
                    : (item.getRegularPrice() != null ? item.getRegularPrice().getCurrencyCode() : null);
            fares.add(new Fare(
                    NAME,
                    item.getDepartureStation(),
                    item.getArrivalStation(),
                    LocalDateTime.parse(item.getStd()),
                    inboundDate,
                    price,
                    currency,
                    null
            ));
        }
        return fares;
    }
}
