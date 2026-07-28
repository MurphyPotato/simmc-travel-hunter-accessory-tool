package com.murphypotato.simmc.travelhunter.domain;

public record AffixContribution(
    String affixId,
    String label,
    double expectedDamageContribution,
    double scorePoints,
    boolean effective
) {
}
