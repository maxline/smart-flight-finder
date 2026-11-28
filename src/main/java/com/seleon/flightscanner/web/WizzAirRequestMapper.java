package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.TripType;
import com.seleon.flightscanner.nearbyairports.IataCode;
import com.seleon.flightscanner.wizzair.TripDuration;

import java.time.YearMonth;
import java.util.Map;

/**
 * Builds a common {@link FareSearchRequest} and reads the Wizz-specific trip duration from the
 * Wizz block form parameters.
 * <p>
 * The Wizz fare finder has no direction (destination is left unset) and is always round trip.
 * The period comes from the common block as whole months.
 */
public final class WizzAirRequestMapper {

    private static final String DEFAULT_CURRENCY = "PLN";

    private WizzAirRequestMapper() {
    }

    public static FareSearchRequest toRequest(Map<String, String> form) {
        FareSearchRequest.FareSearchRequestBuilder builder = FareSearchRequest.builder();

        builder.origin(IataCode.valueOf(required(form, "origin").trim().toUpperCase()));

        // Wizz fare finder searches a whole period of months; each month is taken whole.
        YearMonth from = YearMonth.parse(required(form, "periodFrom").trim());
        YearMonth to = YearMonth.parse(required(form, "periodTo").trim());
        builder.outboundFrom(from.atDay(1));
        builder.outboundTo(to.atEndOfMonth());

        // Wizz fare finder is round trip only; direction is not selected.
        builder.tripType(TripType.ROUND_TRIP);

        String currency = form.get("currency");
        builder.currency(currency != null && !currency.isBlank() ? currency.trim() : DEFAULT_CURRENCY);

        return builder.build();
    }

    /**
     * Reads the Wizz trip duration from the form. Only {@code anytime} and {@code weekend} are
     * offered; an absent value defaults to {@code anytime}.
     */
    public static TripDuration parseTripDuration(Map<String, String> form) {
        String value = form.get("tripDuration");
        if (value == null || value.isBlank()) {
            return TripDuration.ANYTIME;
        }
        String normalized = value.trim().toUpperCase();
        TripDuration duration;
        try {
            duration = TripDuration.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unsupported Wizz trip duration: " + value);
        }
        if (duration != TripDuration.ANYTIME && duration != TripDuration.WEEKEND) {
            throw new IllegalArgumentException("Unsupported Wizz trip duration: " + value);
        }
        return duration;
    }

    private static String required(Map<String, String> form, String key) {
        String value = form.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required parameter: " + key);
        }
        return value;
    }
}
