package com.murphypotato.simmc.travelhunter.domain;

import java.util.Objects;
import java.util.UUID;

public record AffixRecord(
    String id,
    AffixStat stat,
    double value,
    String label,
    String rawText,
    String warning
) {
    public AffixRecord {
        id = clean(id, UUID.randomUUID().toString());
        stat = Objects.requireNonNullElse(stat, AffixStat.OTHER);
        if (!Double.isFinite(value)) value = 0;
        label = clean(label, stat.label());
        rawText = Objects.requireNonNullElse(rawText, "");
        warning = Objects.requireNonNullElse(warning, "");
    }

    public AffixRecord withValue(AffixStat nextStat, double nextValue, String nextLabel) {
        return new AffixRecord(id, nextStat, nextValue, nextLabel, rawText, "");
    }

    private static String clean(String value, String fallback) {
        String result = Objects.requireNonNullElse(value, "").strip();
        return result.isEmpty() ? fallback : result;
    }
}
