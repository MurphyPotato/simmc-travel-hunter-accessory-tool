package com.murphypotato.simmc.travelhunter.domain;

import java.util.Objects;

public record AccessorySource(
    String kind,
    String containerTitle,
    int slotIndex,
    String slotLabel
) {
    public AccessorySource {
        kind = clean(kind, "inventory");
        containerTitle = clean(containerTitle, kind.equals("blank") ? "空白" : "未知来源");
        slotLabel = clean(slotLabel, "槽位 " + slotIndex);
    }

    public static AccessorySource blank(AccessorySlot slot) {
        return new AccessorySource("blank", "空白", -1, slot.label());
    }

    public String stableKey() {
        return kind + "\u001f" + slotIndex;
    }

    private static String clean(String value, String fallback) {
        String result = Objects.requireNonNullElse(value, "").strip();
        return result.isEmpty() ? fallback : result;
    }
}
