package com.murphypotato.simmc.travelhunter.storage;

import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;

import java.time.Instant;
import java.util.List;

public record AccessoryStore(
    String schema,
    int version,
    String savedAt,
    Settings settings,
    List<AccessoryRecord> accessories
) {
    public static final String SCHEMA = "travel-hunter-accessory-tool:v5-fabric-mc1.21.8/accessories";
    public static final int VERSION = 1;

    public AccessoryStore {
        accessories = accessories == null ? List.of() : List.copyOf(accessories);
        settings = settings == null ? new Settings(false) : settings;
    }

    public static AccessoryStore empty() {
        return create(new Settings(false), List.of());
    }

    public static AccessoryStore create(Settings settings, List<AccessoryRecord> accessories) {
        return new AccessoryStore(SCHEMA, VERSION, Instant.now().toString(), settings, accessories);
    }

    public record Settings(boolean alwaysReview) {
    }
}
