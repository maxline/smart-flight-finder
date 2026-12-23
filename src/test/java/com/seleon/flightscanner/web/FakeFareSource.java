package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.common.FareSearchRequest;
import com.seleon.flightscanner.common.FareSource;

import java.util.List;

/**
 * Test double for a FareSource: records the last request and returns a fixed list,
 * or throws to simulate a provider error. No network, no Mockito.
 */
class FakeFareSource implements FareSource {

    private final String name;
    private final List<Fare> fares;
    private final RuntimeException failure;

    FareSearchRequest lastRequest;
    int searchCalls;

    FakeFareSource(String name, List<Fare> fares) {
        this(name, fares, null);
    }

    FakeFareSource(String name, List<Fare> fares, RuntimeException failure) {
        this.name = name;
        this.fares = fares;
        this.failure = failure;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<Fare> search(FareSearchRequest request) {
        this.lastRequest = request;
        this.searchCalls++;
        if (failure != null) {
            throw failure;
        }
        return fares;
    }
}
