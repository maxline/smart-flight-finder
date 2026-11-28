package com.seleon.flightscanner.web;

import com.seleon.flightscanner.common.Fare;
import com.seleon.flightscanner.ryanair.run.RyanAirFareSource;
import com.seleon.flightscanner.utils.FilesUtil;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Loads the last saved RyanAir snapshot from the data directory and normalizes it into common Fares.
 * The page shows this snapshot on open, before any live search runs.
 */
public class RyanAirSnapshotStore {

    private static final String SNAPSHOT_PREFIX = "ryan_air_";
    private static final String SNAPSHOT_SUFFIX = ".json";

    private final Path directory;
    private final RyanAirFareSource normalizer;

    public RyanAirSnapshotStore() {
        this(Path.of(FilesUtil.PATH_RYAN));
    }

    public RyanAirSnapshotStore(Path directory) {
        this(directory, new RyanAirFareSource());
    }

    public RyanAirSnapshotStore(Path directory, RyanAirFareSource normalizer) {
        this.directory = directory;
        this.normalizer = normalizer;
    }

    /**
     * @return the fares from the most recently modified RyanAir snapshot file, or an empty list
     * when no snapshot exists.
     */
    public List<Fare> latestFares() {
        return latestSnapshotFile()
                .map(file -> normalizer.normalize(read(file)))
                .orElseGet(List::of);
    }

    private Optional<Path> latestSnapshotFile() {
        if (!Files.isDirectory(directory)) {
            return Optional.empty();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(RyanAirSnapshotStore::isSnapshot)
                    .max(Comparator.comparingLong(path -> path.toFile().lastModified()));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to list RyanAir snapshots in " + directory, e);
        }
    }

    private static boolean isSnapshot(Path path) {
        String name = path.getFileName().toString();
        return name.startsWith(SNAPSHOT_PREFIX) && name.endsWith(SNAPSHOT_SUFFIX);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read RyanAir snapshot " + file, e);
        }
    }
}
