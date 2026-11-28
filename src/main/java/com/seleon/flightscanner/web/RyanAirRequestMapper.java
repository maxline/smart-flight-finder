package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.HolidayType;
import com.seleon.flightscanner.common.TripType;
import com.seleon.flightscanner.nearbyairports.IataCode;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Builds a common {@link FareSearchRequest} from the RyanAir form parameters.
 * <p>
 * The "exact date" checkbox lives only in the RyanAir block. When it is off (the default),
 * the period is given as months and each month is taken whole, from its first to its last day.
 */
public final class RyanAirRequestMapper {

    private static final String DEFAULT_CURRENCY = "PLN";

    private RyanAirRequestMapper() {
    }

    public static FareSearchRequest toRequest(Map<String, String> form) {
        FareSearchRequest.FareSearchRequestBuilder builder = FareSearchRequest.builder();

        builder.origin(IataCode.valueOf(required(form, "origin").trim().toUpperCase()));
        builder.tripType(parseTripType(form.get("tripType")));

        String holidayType = form.get("holidayType");
        if (holidayType != null && !holidayType.isBlank()) {
            builder.holidayType(HolidayType.valueOf(holidayType.trim().toUpperCase()));
        }

        applyOutboundRange(builder, form);
        applyDaysOfWeek(builder, form.get("days"));
        applyTime(form.get("timeFrom"), builder::departureTimeFrom);
        applyTime(form.get("timeTo"), builder::departureTimeTo);

        String maxPrice = form.get("maxPrice");
        if (maxPrice != null && !maxPrice.isBlank()) {
            builder.maxPrice(new BigDecimal(maxPrice.trim()));
        }

        String currency = form.get("currency");
        builder.currency(currency != null && !currency.isBlank() ? currency.trim() : DEFAULT_CURRENCY);

        return builder.build();
    }

    private static void applyOutboundRange(FareSearchRequest.FareSearchRequestBuilder builder, Map<String, String> form) {
        boolean exactDate = Boolean.parseBoolean(form.getOrDefault("exactDate", "false"));
        if (exactDate) {
            builder.outboundFrom(LocalDate.parse(required(form, "exactFrom").trim()));
            builder.outboundTo(LocalDate.parse(required(form, "exactTo").trim()));
        } else {
            // Exact date off: period is whole months, each from the first to the last day.
            YearMonth from = YearMonth.parse(required(form, "periodFrom").trim());
            YearMonth to = YearMonth.parse(required(form, "periodTo").trim());
            builder.outboundFrom(from.atDay(1));
            builder.outboundTo(to.atEndOfMonth());
        }
    }

    private static void applyDaysOfWeek(FareSearchRequest.FareSearchRequestBuilder builder, String days) {
        if (days == null || days.isBlank()) {
            return; // adapter treats empty as all seven days
        }
        Set<DayOfWeek> parsed = new LinkedHashSet<>();
        for (String day : days.split(",")) {
            if (!day.isBlank()) {
                parsed.add(DayOfWeek.valueOf(day.trim().toUpperCase()));
            }
        }
        builder.daysOfWeek(parsed);
    }

    private static void applyTime(String value, java.util.function.Consumer<LocalTime> setter) {
        if (value != null && !value.isBlank()) {
            setter.accept(LocalTime.parse(value.trim()));
        }
    }

    private static TripType parseTripType(String value) {
        if (value == null || value.isBlank()) {
            return TripType.ONE_WAY;
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(TripType.values())
                .filter(t -> t.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown trip type: " + value));
    }

    private static String required(Map<String, String> form, String key) {
        String value = form.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required parameter: " + key);
        }
        return value;
    }
}
