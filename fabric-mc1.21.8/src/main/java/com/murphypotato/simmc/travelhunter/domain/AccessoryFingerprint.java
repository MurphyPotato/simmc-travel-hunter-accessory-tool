package com.murphypotato.simmc.travelhunter.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class AccessoryFingerprint {
    private AccessoryFingerprint() {
    }

    public static String compute(AccessoryRecord accessory) {
        StringBuilder canonical = new StringBuilder()
            .append(accessory.name()).append('\u001f')
            .append(accessory.slot().id()).append('\u001f')
            .append(accessory.quality().id()).append('\u001f')
            .append(accessory.level()).append('\u001f')
            .append(accessory.itemId());
        for (AffixRecord affix : accessory.affixes()) {
            canonical.append('\u001e')
                .append(affix.stat().id()).append('\u001f')
                .append(Double.toString(affix.value())).append('\u001f')
                .append(affix.label());
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }
}
