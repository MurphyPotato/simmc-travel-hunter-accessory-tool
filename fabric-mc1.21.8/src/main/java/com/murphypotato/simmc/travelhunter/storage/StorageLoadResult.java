package com.murphypotato.simmc.travelhunter.storage;

public record StorageLoadResult(
    AccessoryStore store,
    boolean corrupted,
    String error
) {
}
