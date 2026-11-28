package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.common.FareSource;
import com.seleon.flightscanner.ryanair.run.RyanAirFareSource;

import java.util.List;
import java.util.Map;

/**
 * Web-layer orchestration for the fare finder. Each provider has its own snapshot and its own
 * live search; searches are never mixed. For now only RyanAir is wired (issue #5).
 */
public class FareFinderService {

    private final FareSource ryanAir;
    private final RyanAirSnapshotStore ryanAirSnapshots;

    public FareFinderService() {
        this(new RyanAirFareSource(), new RyanAirSnapshotStore());
    }

    public FareFinderService(FareSource ryanAir, RyanAirSnapshotStore ryanAirSnapshots) {
        this.ryanAir = ryanAir;
        this.ryanAirSnapshots = ryanAirSnapshots;
    }

    /** Fares from the last saved RyanAir snapshot, shown on page open. */
    public List<Fare> ryanAirSnapshot() {
        return ryanAirSnapshots.latestFares();
    }

    /** Live RyanAir search built from the current RyanAir form values. */
    public List<Fare> ryanAirSearch(Map<String, String> form) {
        return ryanAir.search(RyanAirRequestMapper.toRequest(form));
    }
}
