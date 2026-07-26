package com.murphypotato.simmc.travelhunter.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AccessoryLibrary {
    private final List<AccessoryRecord> accessories = new ArrayList<>();

    public AccessoryLibrary(List<AccessoryRecord> initial) {
        if (initial != null) accessories.addAll(initial);
    }

    public List<AccessoryRecord> items() {
        return List.copyOf(accessories);
    }

    public UpsertResult upsertScanned(AccessoryRecord scanned) {
        String fingerprint = scanned.fingerprint().isBlank()
            ? AccessoryFingerprint.compute(scanned)
            : scanned.fingerprint();
        AccessoryRecord normalized = scanned.withIdentity(scanned.id(), fingerprint);

        for (int index = 0; index < accessories.size(); index++) {
            AccessoryRecord existing = accessories.get(index);
            if (existing.fingerprint().equals(fingerprint)
                && existing.source().stableKey().equals(normalized.source().stableKey())) {
                AccessoryRecord refreshed = normalized.withIdentity(existing.id(), fingerprint);
                accessories.set(index, refreshed);
                return new UpsertResult(refreshed, false);
            }
        }

        accessories.add(normalized);
        return new UpsertResult(normalized, true);
    }

    public Optional<AccessoryRecord> find(String id) {
        return accessories.stream().filter(item -> item.id().equals(id)).findFirst();
    }

    public boolean update(AccessoryRecord edited) {
        for (int index = 0; index < accessories.size(); index++) {
            if (accessories.get(index).id().equals(edited.id())) {
                String fingerprint = AccessoryFingerprint.compute(edited);
                accessories.set(index, edited.withIdentity(edited.id(), fingerprint));
                return true;
            }
        }
        return false;
    }

    public boolean remove(String id) {
        return accessories.removeIf(item -> item.id().equals(id));
    }

    public void clear() {
        accessories.clear();
    }

    public record UpsertResult(AccessoryRecord accessory, boolean added) {
    }
}
