package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.domain.AccessoryCalculator;
import com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint;
import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessoryScore;
import com.murphypotato.simmc.travelhunter.domain.AccessoryScorer;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import com.murphypotato.simmc.travelhunter.domain.LoadoutAnalysis;
import com.murphypotato.simmc.travelhunter.domain.LoadoutResult;
import com.murphypotato.simmc.travelhunter.domain.LoadoutScore;
import com.murphypotato.simmc.travelhunter.domain.RiskLevel;
import com.murphypotato.simmc.travelhunter.domain.StabilityCalculator;
import com.murphypotato.simmc.travelhunter.domain.StabilityProfile;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class AccessoryScoringAndStabilityTest {
    private static final double TOLERANCE = 1e-6;

    @Test
    void tenAttackRiskUsesExactBinomialProbabilityWithoutCombatSampling() {
        StabilityProfile tenPercent = StabilityCalculator.analyze(
            AccessoryCalculator.evaluate(set(item("burst", AccessorySlot.MAIN_RING,
                stat(AffixStat.HUNTER_CRIT_CHANCE, 10),
                stat(AffixStat.HUNTER_CRIT_DAMAGE, 1))), WeaponMode.BOW)
        );

        assertEquals(Math.pow(0.9, 10), tenPercent.noCritTenProbability(), TOLERANCE);
        assertEquals(10, tenPercent.stableFloor80(), TOLERANCE);
        assertEquals(RiskLevel.CAUTION, tenPercent.riskLevel());

        StabilityProfile fiftyPercent = StabilityCalculator.analyze(
            AccessoryCalculator.evaluate(set(item("balanced", AccessorySlot.MAIN_RING,
                stat(AffixStat.HUNTER_CRIT_CHANCE, 50),
                stat(AffixStat.HUNTER_CRIT_DAMAGE, 1))), WeaponMode.BOW)
        );
        assertEquals(14, fiftyPercent.stableFloor80(), TOLERANCE);
        assertEquals(RiskLevel.NONE, fiftyPercent.riskLevel());
    }

    @Test
    void zeroCritChanceWarnsThatCritDamageIsIneffective() {
        StabilityProfile profile = StabilityCalculator.analyze(
            AccessoryCalculator.evaluate(set(item("zero", AccessorySlot.MAIN_RING,
                stat(AffixStat.HUNTER_CRIT_DAMAGE, 1))), WeaponMode.BOW)
        );
        assertTrue(profile.warnings().stream().anyMatch(value -> value.contains("爆伤几乎不产生")));
        assertFalse(profile.risky());
    }

    @Test
    void riskyExpectedPlanGetsStableAlternativeWithinFivePercent() {
        AccessoryRecord burst = item("burst", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 5),
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 1.2));
        AccessoryRecord steady = item("steady", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_DAMAGE_MULTIPLIER, 0.055));

        LoadoutAnalysis analysis = AccessoryCalculator.analyze(List.of(burst, steady), WeaponMode.BOW);
        assertEquals("burst", analysis.expected().accessories().get(AccessorySlot.MAIN_RING).id());
        assertEquals(RiskLevel.HIGH, analysis.expectedStability().riskLevel());
        assertTrue(analysis.stable().isPresent());
        assertEquals("steady", analysis.stable().orElseThrow().accessories().get(AccessorySlot.MAIN_RING).id());
        assertTrue(analysis.stable().orElseThrow().breakdown().expected()
            >= analysis.expected().breakdown().expected() * 0.95 - TOLERANCE);
        assertTrue(analysis.stableStability().orElseThrow().stableFloor80()
            >= analysis.expectedStability().stableFloor80() * 1.01 - TOLERANCE);
    }

    @Test
    void safeExpectedPlanDoesNotCreateRedundantStableVariant() {
        AccessoryRecord item = item("safe", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 100),
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 0.5));
        LoadoutAnalysis analysis = AccessoryCalculator.analyze(List.of(item), WeaponMode.SWORD);
        assertEquals(RiskLevel.NONE, analysis.expectedStability().riskLevel());
        assertTrue(analysis.stable().isEmpty());
    }

    @Test
    void shapleySplitsCritInteractionAndRemainsAdditive() {
        AccessoryRecord candidate = item("candidate", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 50),
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 0.5));
        EnumMap<AccessorySlot, AccessoryRecord> context = set(candidate);
        AccessoryScore score = AccessoryScorer.score(candidate, context, 12.5, WeaponMode.BOW);

        assertEquals(25, score.totalScore(), TOLERANCE);
        assertEquals(12.5, score.affixes().get(0).scorePoints(), TOLERANCE);
        assertEquals(12.5, score.affixes().get(1).scorePoints(), TOLERANCE);
        assertEquals(2.5, score.affixes().stream().mapToDouble(value -> value.expectedDamageContribution()).sum(), TOLERANCE);
    }

    @Test
    void scoresAcrossTheSelectedCombinationEqualItsGainOverFourBlankSlots() {
        AccessoryRecord chance = item("chance", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 50));
        AccessoryRecord damage = item("damage", AccessorySlot.SUB_RING,
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 0.5));
        LoadoutResult reference = AccessoryCalculator.optimize(List.of(chance, damage), WeaponMode.BOW);
        Map<String, AccessoryScore> scores = AccessoryScorer.scorePool(List.of(chance, damage), reference, WeaponMode.BOW);

        double combinedScore = scores.get("chance").totalScore() + scores.get("damage").totalScore();
        assertEquals((reference.breakdown().expected() - AccessoryCalculator.BASE_DAMAGE) * 10, combinedScore, TOLERANCE);
    }

    @Test
    void candidateScoreUsesReferenceReplacementContext() {
        AccessoryRecord chance = item("chance", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 50));
        AccessoryRecord damage = item("damage", AccessorySlot.SUB_RING,
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 0.5));
        LoadoutResult reference = AccessoryCalculator.optimize(List.of(chance, damage), WeaponMode.BOW);

        Map<String, AccessoryScore> scores = AccessoryScorer.scorePool(List.of(chance, damage), reference, WeaponMode.BOW);
        assertEquals(12.5, scores.get("chance").totalScore(), TOLERANCE);
        assertEquals(12.5, scores.get("damage").totalScore(), TOLERANCE);
        assertEquals(0, scores.get("chance").gapToBest(), TOLERANCE);
    }

    @Test
    void oppositeWeaponAndNonDamageAffixesScoreZero() {
        AccessoryRecord candidate = item("bow-only", AccessorySlot.MAIN_RING,
            stat(AffixStat.BOW_EXTRA_DAMAGE, 20),
            stat(AffixStat.OTHER, 2.5),
            stat(AffixStat.OTHER, 1));
        AccessoryScore sword = AccessoryScorer.score(candidate, set(candidate), 10, WeaponMode.SWORD);
        assertEquals(0, sword.totalScore(), TOLERANCE);
        assertTrue(sword.affixes().stream().noneMatch(value -> value.effective()));
    }

    @Test
    void critChanceCapDoesNotCreateScoreBeyondCappedExpectedDamage() {
        AccessoryRecord candidate = item("cap", AccessorySlot.SUB_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 60),
            stat(AffixStat.HUNTER_CRIT_CHANCE, 60),
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 0.5));
        AccessoryScore score = AccessoryScorer.score(candidate, set(candidate), 15, WeaponMode.BOW);
        assertEquals(50, score.totalScore(), TOLERANCE);
        assertEquals(5, score.affixes().stream().mapToDouble(value -> value.expectedDamageContribution()).sum(), TOLERANCE);
        assertEquals(score.affixes().get(0).scorePoints(), score.affixes().get(1).scorePoints(), TOLERANCE);
    }

    @Test
    void loadoutScoreUsesItsOwnCombinationAndAggregatesEffectiveAffixes() {
        AccessoryRecord chance = item("chance", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 25),
            stat(AffixStat.HUNTER_CRIT_CHANCE, 10));
        AccessoryRecord damage = item("damage", AccessorySlot.SUB_RING,
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 0.5),
            stat(AffixStat.BOW_EXTRA_DAMAGE, 5),
            stat(AffixStat.SWORD_EXTRA_DAMAGE, 20));
        LoadoutResult loadout = AccessoryCalculator.optimize(List.of(chance, damage), WeaponMode.BOW);

        LoadoutScore score = AccessoryScorer.scoreLoadout(loadout, WeaponMode.BOW);
        assertTrue(score.available());
        assertEquals((loadout.breakdown().expected() - 10) * 10, score.totalScore(), TOLERANCE);
        assertEquals(score.totalScore(), score.accessoryScores().values().stream().mapToDouble(Double::doubleValue).sum(), TOLERANCE);
        assertEquals(35, score.effectiveAffixTotals().get(AffixStat.HUNTER_CRIT_CHANCE), TOLERANCE);
        assertFalse(score.effectiveAffixTotals().containsKey(AffixStat.SWORD_EXTRA_DAMAGE));
    }

    @Test
    void expectedAndStableVariantsReceiveIndependentLoadoutScores() {
        AccessoryRecord burst = item("burst", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_CRIT_CHANCE, 5),
            stat(AffixStat.HUNTER_CRIT_DAMAGE, 1.2));
        AccessoryRecord steady = item("steady", AccessorySlot.MAIN_RING,
            stat(AffixStat.HUNTER_DAMAGE_MULTIPLIER, 0.055));
        LoadoutAnalysis analysis = AccessoryCalculator.analyze(List.of(burst, steady), WeaponMode.BOW);

        LoadoutScore expected = AccessoryScorer.scoreLoadout(analysis.expected(), WeaponMode.BOW);
        LoadoutScore stable = AccessoryScorer.scoreLoadout(analysis.stable().orElseThrow(), WeaponMode.BOW);
        assertTrue(expected.accessoryScores().containsKey("burst"));
        assertFalse(expected.accessoryScores().containsKey("steady"));
        assertTrue(stable.accessoryScores().containsKey("steady"));
        assertFalse(stable.accessoryScores().containsKey("burst"));
        assertEquals((analysis.stable().orElseThrow().breakdown().expected() - 10) * 10, stable.totalScore(), TOLERANCE);
    }

    private static EnumMap<AccessorySlot, AccessoryRecord> set(AccessoryRecord... items) {
        EnumMap<AccessorySlot, AccessoryRecord> result = new EnumMap<>(AccessorySlot.class);
        for (AccessorySlot slot : AccessorySlot.values()) result.put(slot, AccessoryRecord.blank(slot));
        for (AccessoryRecord item : items) result.put(item.slot(), item);
        return result;
    }

    private static AccessoryRecord item(String id, AccessorySlot slot, AffixRecord... affixes) {
        AccessoryRecord result = new AccessoryRecord(
            id, "", id, slot, AccessoryQuality.DIVINE, 8, List.of(affixes), "minecraft:diamond",
            new AccessorySource("fixture", "fixture", slot.ordinal(), slot.label())
        );
        return result.withIdentity(id, AccessoryFingerprint.compute(result));
    }

    private static AffixRecord stat(AffixStat stat, double value) {
        return new AffixRecord(java.util.UUID.randomUUID().toString(), stat, value,
            com.murphypotato.simmc.travelhunter.domain.AffixUnit.NONE, stat.label(), "", "");
    }
}
