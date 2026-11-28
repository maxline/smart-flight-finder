package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.common.FareSource;
import com.seleon.flightscanner.ryanair.run.RyanAirFareSource;
import com.seleon.flightscanner.wizzair.TripDuration;
import com.seleon.flightscanner.wizzair.WizzAirFareSource;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Web-layer orchestration for the fare finder. Each provider has its own live search; searches are
 * never mixed. RyanAir also shows the last saved snapshot on page open.
 * <p>
 * The Wizz source is created per request from its trip duration (a Wizz-specific filter that has no
 * place in the common request), so the duration is supplied by a factory.
 */
public class FareFinderService {

    private final FareSource ryanAir;
    private final RyanAirSnapshotStore ryanAirSnapshots;
    private final Function<TripDuration, FareSource> wizzAirFactory;

    public FareFinderService() {
        this(new RyanAirFareSource(), new RyanAirSnapshotStore());
    }

    public FareFinderService(FareSource ryanAir, RyanAirSnapshotStore ryanAirSnapshots) {
        this(ryanAir, ryanAirSnapshots, WizzAirFareSource::new);
    }

    public FareFinderService(FareSource ryanAir,
                             RyanAirSnapshotStore ryanAirSnapshots,
                             Function<TripDuration, FareSource> wizzAirFactory) {
        this.ryanAir = ryanAir;
        this.ryanAirSnapshots = ryanAirSnapshots;
        this.wizzAirFactory = wizzAirFactory;
    }

    /** Fares from the last saved RyanAir snapshot, shown on page open. */
    public List<Fare> ryanAirSnapshot() {
        return ryanAirSnapshots.latestFares();
    }

    /** Live RyanAir search built from the current RyanAir form values. */
    public List<Fare> ryanAirSearch(Map<String, String> form) {
        return ryanAir.search(RyanAirRequestMapper.toRequest(form));
    }

    /** Live Wizz Air search built from the current Wizz form values. */
    public List<Fare> wizzAirSearch(Map<String, String> form) {
        TripDuration duration = WizzAirRequestMapper.parseTripDuration(form);
        return wizzAirFactory.apply(duration).search(WizzAirRequestMapper.toRequest(form));
    }
}
