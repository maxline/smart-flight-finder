# Handoff: fare finder UI prototype (RyanAir + Wizz Air)

## Focus for the next session

Build a prototype web UI that runs fare searches for RyanAir and Wizz Air fare finder through the common service layer. The design is settled (see below). The web layer is a thin shell over the Java services.

## Repo and state

- Project: `/Users/mac/Projects/smart-flight-finder` (Maven, Java 21, Spring Boot parent in `pom.xml`, but no web framework in use yet).
- Branch: `coding-with-ai-hero-agent`. Latest commit `c94a95a` ("[FSA-022] ... add glossary, tests and common data") contains everything from the design session: common types, `RyanAirFareSource`, the two RyanAir test classes, the glossary, and the agent docs.
- Uncommitted: `data/ryanair/ryan_air_WRO_ONE_WAY_003.json` (modified by a live run; not ours to commit blindly).
- Build: on JDK 25 compilation fails because Lombok 1.18.36 in `pom.xml` cannot process annotations. Run with JDK 21: `JAVA_HOME=/Users/mac/Library/Java/JavaVirtualMachines/azul-21.0.9/Contents/Home mvn test`. Upgrading Lombok to 1.18.42 (already in the local Maven cache) is a pending decision for the user.

## Where the decisions live

- Terms: `GLOSSARY.md` (FareSource, Fare, Origin, Holiday type, Fare finder, Exact date mode, common vs provider-specific parameters, search request).
- Agent setup: `CLAUDE.md` (`## Agent skills` block), `docs/agents/issue-tracker.md` (GitHub), `docs/agents/triage-labels.md`, `docs/agents/domain.md`.
- Code: `src/main/java/com/seleon/flightscanner/common/` (FareSource, FareSearchRequest, Fare, TripType, HolidayType), `src/main/java/com/seleon/flightscanner/ryanair/run/RyanAirFareSource.java`.

The design decisions made in conversation (not written elsewhere):

1. Web UI: built-in `com.sun.net.httpserver` plus one static HTML page with JavaScript, no new dependencies. Search logic stays in the service layer.
2. Results: each provider has its own button and its own search. Searches do not run in parallel and are never combined. Results are shown in separate tables per provider.
3. Snapshot or live: the page shows the latest saved snapshot from `data/` by default. A "refresh" button runs a live search.
4. Common form block contains only the filters that overlap: origin, period, trip type. Passengers are fixed at 1 and not shown.
5. Provider-specific filters are never dropped. Each provider has its own block in the form. For RyanAir: holiday type, days of week, departure time window, duration, max price, "Exact date" checkbox (RyanAir only). The checkbox is off by default: period is then months, each taken as the first to last day of the month.
6. Wizz fare finder: origin plus a list of months, trip type, trip duration (`anytime` and `weekend` only, from the enum, verify in testing). No destination: the destination is "anywhere". No client-side day/time/price filters for now.
7. Wizz `fareFind` must build its request from form parameters, using the live example in `WizzAirFareSearch.java` (`makeWizzAirApiCall`, endpoint `SmartSearchCheapFlightsV2`) as the reference format.
8. Q25 default (not explicitly confirmed by the user): the "exact date" checkbox sits in the RyanAir block, not the common block.

## Current code status

- `RyanAirFareSource` (ryanair/run): maps `FareSearchRequest` to RyanAir parameters, calls `RyanAirSearch.urlCreator` (now package-private), checks the HTTP status, normalizes the response to `Fare`. Missing holiday type raises `IllegalArgumentException`. Missing days default to all seven, missing times default to 00:00 and 23:59, missing max price defaults to 10000.
- `RyanAirSearch.main` still runs the old path, unchanged apart from `urlCreator` visibility.
- Wizz: not migrated. `WizzAirFareSearch.fareFind` sends a hardcoded weekend payload for March and ignores its parameters (bug, planned fix). It also sends no `x-kpsdk-*` headers or cookies, so a live call may be rejected. Unverified.
- Web UI: nothing written yet.

## Known issues and open questions

- RyanAir: when no return date is given, the inbound range is computed as `outboundTo + 4 days`, which gives `2027-01-04` for December. This is the original behaviour, kept on purpose and covered by a test. Decide whether to change it (offset from the start instead).
- RyanAir: pagination (`nextPage`) is not implemented. The format of `nextPage` has not been seen in any saved response yet.
- RyanAir: the destination airport is not sent. The current URL has no parameter for it. Check the API.
- Wizz: confirm live behaviour (headers, anti-bot) with one real request. Confirm whether `arrivalStations: null` means "anywhere". Confirm whether other trip durations work.
- Running `RyanAirSearch.main` overwrites `data/ryanair/*.json`. Copy files first if you need them.

## Suggested skills

- `prototype`: to shape the UI prototype quickly and to test whether the form layout works before building it properly.
- `tdd`: for `WizzAirFareSource` and the Wizz request builder, and for any new `FareSource` behaviour.
- `diagnosing-bugs`: when the live Wizz request fails or returns unexpected data.
- `research`: to find out how Wizz fare finder works if the repo code is not enough.
- `codebase-design`: to check the `FareSource` boundary and the web layer's dependency on services.
- `domain-modeling`: to update `GLOSSARY.md` when a new term is settled (for example, the snapshot versus live search terms).
- `run`: to start the app and check the UI in a browser.
- `code-review`: before committing the UI work.
