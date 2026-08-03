package com.murphypotato.simmc.travelhunter;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import com.murphypotato.simmc.travelhunter.parser.ParseResult;
import com.murphypotato.simmc.travelhunter.parser.ParseState;
import com.murphypotato.simmc.travelhunter.parser.TooltipParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class TooltipParserFixtureTest {
    private static final Gson GSON = new Gson();
    private static final TooltipParser PARSER = new TooltipParser();
    private static JsonObject root;

    @BeforeAll
    static void loadFixtures() throws IOException {
        Path path = Path.of(System.getProperty("travelHunterFixturesDir")).resolve("tooltip-text-fixtures.json");
        root = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), JsonObject.class);
    }

    @Test
    void numericGrammarAcceptsPlusDigitsDotAndOptionalTrailingPercent() {
        JsonObject grammar = root.getAsJsonObject("numericGrammar");
        for (JsonElement value : grammar.getAsJsonArray("accepted")) {
            assertTrue(TooltipParser.isValidNumericValue(value.getAsString()), value.getAsString());
        }
        for (JsonElement value : grammar.getAsJsonArray("rejected")) {
            assertFalse(TooltipParser.isValidNumericValue(value.getAsString()), value.getAsString());
        }
    }

    @Test
    void nonFiniteNumericTextCannotBeSilentlyStoredAsZero() {
        String huge = "9".repeat(400);
        ParseResult parsed = PARSER.parse(
            List.of("精良饰品『主戒指』 +3", "速度 +" + huge + "%"),
            "minecraft:paper",
            source(),
            false
        );

        assertFalse(parsed.accepted());
        assertTrue(parsed.reasons().contains("invalid-affix-value"));
        assertTrue(parsed.accessory().affixes().isEmpty());
    }

    @Test
    void percentAttributesAreStructuredAndCountTowardDivineLevelEight() {
        ParseResult result = PARSER.parse(List.of(
            "神铸指环『副戒指』 +8",
            "速度 +1.00%",
            "『方块交互距离』 +0.24%",
            "+2.50% 跳跃速度",
            "旅猎暴击效果 +0.28"
        ), "minecraft:flow_banner_pattern", source(), false);

        assertTrue(result.accepted());
        assertEquals(4, result.accessory().affixes().size());
        assertEquals(AffixStat.OTHER, result.accessory().affixes().getFirst().stat());
        assertEquals(com.murphypotato.simmc.travelhunter.domain.AffixUnit.PERCENT,
            result.accessory().affixes().getFirst().unit());
        assertEquals(com.murphypotato.simmc.travelhunter.domain.AffixUnit.PERCENT,
            result.accessory().affixes().get(1).unit());
        assertEquals(com.murphypotato.simmc.travelhunter.domain.AffixUnit.PERCENT,
            result.accessory().affixes().get(2).unit());
        assertEquals("速度 +1%", result.accessory().affixes().getFirst().displayText());
    }

    @Test
    void canonicalDivineTooltipPreservesRepeatedAffixes() {
        ParseResult result = parse("canonical-divine-sub-ring-repeated-affix");
        assertEquals(ParseState.ACCEPTED, result.state());
        assertEquals(AccessorySlot.SUB_RING, result.accessory().slot());
        assertEquals(8, result.detectedLevel());
        assertEquals(4, result.accessory().affixes().size());
        assertEquals(AffixStat.SWORD_MASTERY_MULTIPLIER, result.accessory().affixes().get(0).stat());
        assertEquals(AffixStat.SWORD_MASTERY_MULTIPLIER, result.accessory().affixes().get(1).stat());
        assertEquals(8.5, result.accessory().affixes().get(2).value(), 1e-9);
        assertEquals(AffixStat.OTHER, result.accessory().affixes().get(3).stat());
    }

    @Test
    void knownFineTooltipCanAutoEnterTheLibrary() {
        ParseResult result = parse("canonical-fine-main-amulet");
        assertTrue(result.accepted());
        assertEquals(3, result.allowedAffixCount());
        assertEquals(3, result.accessory().affixes().size());
    }

    @Test
    void unknownCombatLineCannotBeSilentlyClassifiedAsOther() {
        ParseResult result = parse("unknown-combat-line-requires-review");
        assertEquals(ParseState.NEEDS_REVIEW, result.state());
        assertTrue(result.reasons().contains("unknown-combat-affix"));
        assertTrue(result.suspiciousLines().stream().anyMatch(line -> line.contains("旅猎贯穿伤害")));
    }

    @Test
    void ordinaryNonDamageStatsStayIgnoredAndCanAutoEnter() {
        ParseResult result = parse("ordinary-vanilla-line-is-other");
        assertTrue(result.accepted());
        assertTrue(result.accessory().affixes().stream().allMatch(affix -> !affix.stat().combat()));
    }

    @Test
    void missingLevelIsNeverInferredFromAnAffixValue() {
        ParseResult result = parse("missing-title-level-never-inferred-from-affix");
        assertNull(result.detectedLevel());
        assertTrue(result.reasons().contains("missing-title-level"));
    }

    @Test
    void totalAffixCapsMatchDimFineAndDivineRules() {
        ParseResult overLimit = parse("affix-count-over-limit-requires-review");
        assertEquals(2, overLimit.allowedAffixCount());
        assertEquals(3, overLimit.accessory().affixes().size());
        assertTrue(overLimit.reasons().contains("affix-count-over-limit"));

        assertEquals(2, com.murphypotato.simmc.travelhunter.domain.AccessoryQuality.DIM.totalAffixSlots(3));
        assertEquals(3, com.murphypotato.simmc.travelhunter.domain.AccessoryQuality.FINE.totalAffixSlots(5));
        assertEquals(4, com.murphypotato.simmc.travelhunter.domain.AccessoryQuality.DIVINE.totalAffixSlots(8));
    }

    @Test
    void outOfRangeValueIsFlaggedWithoutDecimalRescaling() {
        ParseResult result = parse("out-of-range-is-not-rescaled");
        assertEquals(0.82, result.accessory().affixes().getFirst().value(), 1e-9);
        assertTrue(result.reasons().contains("value-outside-advisory-range"));
    }

    @Test
    void alwaysReviewForcesOtherwiseValidResultsIntoReview() {
        JsonObject testCase = findCase("canonical-fine-main-amulet");
        ParseResult result = PARSER.parse(lines(testCase), "minecraft:diamond", source(), true);
        assertEquals(ParseState.NEEDS_REVIEW, result.state());
        assertTrue(result.reasons().contains("always-review-enabled"));
    }

    @Test
    void ordinaryInventoryItemsAreNotAddedToTheReviewQueue() {
        assertFalse(TooltipParser.mayBeAccessory(List.of(
            "钻石剑",
            "在主手时：",
            "7 攻击伤害"
        )));
        assertFalse(TooltipParser.mayBeAccessory(List.of(
            "钻石头盔",
            "额外氧气 +10",
            "护甲值 +3"
        )));
        assertFalse(TooltipParser.mayBeAccessory(List.of(
            "雷电射线注能杖",
            "额外伤害 +8.5",
            "旅猎射线伤害 +0.07"
        )));
        assertTrue(TooltipParser.mayBeAccessory(List.of(
            "精工戒指『主戒指』 +5",
            "『旅猎暴击效果』 +0.36"
        )));
    }

    @Test
    void combatLoreWithoutAnExplicitAccessorySlotMarkerIsIgnored() {
        List<String> lines = List.of(
            "名称格式已经变化",
            "『旅猎暴击效果』 +0.36"
        );

        assertFalse(TooltipParser.mayBeAccessory(lines));
    }

    @Test
    void explicitSlotMarkerWithMissingTitleFieldsStillRequiresReview() {
        ParseResult result = PARSER.parse(List.of(
            "名称格式已经变化『主戒指』",
            "『旅猎暴击效果』 +0.36"
        ), "minecraft:diamond", source(), false);

        assertEquals(ParseState.NEEDS_REVIEW, result.state());
        assertTrue(result.reasons().contains("missing-title-quality"));
        assertTrue(result.reasonMessages().contains("未识别品质"));
    }

    @Test
    void hunterDamageMultiplierPointTenIsWithinTheUpdatedAdvisoryRange() {
        ParseResult result = PARSER.parse(List.of(
            "黯淡指环『主戒指』 +3",
            "『旅猎伤害倍率』 +0.10",
            "『旅猎暴击效果』 +0.36"
        ), "minecraft:diamond", source(), false);

        assertTrue(result.accepted());
        assertFalse(result.reasons().contains("value-outside-advisory-range"));
        assertEquals("0.02-0.10", AffixStat.HUNTER_DAMAGE_MULTIPLIER.advisoryRangeLabel());
    }

    @Test
    void rangeWarningsIdentifyTheExactAffixAndRemainAdvisory() {
        ParseResult result = PARSER.parse(List.of(
            "黯淡指环『主戒指』 +3",
            "『旅猎伤害倍率』 +0.11",
            "『旅猎暴击效果』 +0.36"
        ), "minecraft:diamond", source(), false);

        assertTrue(result.reviewMessages().stream().anyMatch(message ->
            message.contains("旅猎伤害倍率 +0.11")
                && message.contains("0.02-0.10")
                && message.contains("仅作提示")
        ));
    }

    @Test
    void parsesAllSupportedPropertyLayoutsAndPreservesUnknownValues() {
        ParseResult result = PARSER.parse(List.of(
            "神铸指环『主戒指』 +8",
            "『旅猎暴击效果』 +0.36",
            "方块交互距离 +1.58",
            "+8.50 旅猎暴击概率",
            "+0.07 剑专精伤害倍率"
        ), "minecraft:diamond", source(), false);

        assertTrue(result.accepted());
        assertEquals(4, result.accessory().affixes().size());
        assertEquals(AffixStat.OTHER, result.accessory().affixes().get(1).stat());
        assertEquals("方块交互距离", result.accessory().affixes().get(1).label());
        assertEquals(1.58, result.accessory().affixes().get(1).value(), 1e-9);
        assertEquals(AffixStat.HUNTER_CRIT_CHANCE, result.accessory().affixes().get(2).stat());
        assertEquals(AffixStat.SWORD_MASTERY_MULTIPLIER, result.accessory().affixes().get(3).stat());
    }

    @Test
    void ignoresTitleEnhancementLoreSeparatorsAndTextWithoutNumericValue() {
        ParseResult result = PARSER.parse(List.of(
            "精工护符『副护符』 +5",
            "----------------",
            "这是一段饰品说明文字",
            "每层提高 +0.02",
            "+5",
            "『旅猎伤害倍率』 +0.07",
            "潜行速度 +0.10",
            "+1.58 弓专精最终伤害"
        ), "minecraft:diamond", source(), false);

        assertTrue(result.accepted());
        assertEquals(3, result.accessory().affixes().size());
        assertTrue(result.accessory().affixes().stream().noneMatch(affix -> affix.label().contains("说明")));
    }

    @Test
    void preservesUnknownNumericCombatAttributesForReviewInsteadOfDroppingThemAsLore() {
        ParseResult result = PARSER.parse(List.of(
            "神铸指环『主戒指』 +3",
            "未知伤害提高 +0.02",
            "『旅猎暴击效果』 +0.36",
            "每层提高 +0.02"
        ), "minecraft:diamond", source(), false);

        assertEquals(ParseState.NEEDS_REVIEW, result.state());
        assertTrue(result.reasons().contains("unknown-combat-affix"));
        assertEquals(2, result.accessory().affixes().size());
        assertEquals(AffixStat.OTHER, result.accessory().affixes().getFirst().stat());
        assertEquals("未知伤害提高", result.accessory().affixes().getFirst().label());
        assertTrue(result.accessory().affixes().stream().noneMatch(affix -> affix.label().contains("每层")));
    }

    @Test
    void confirmedSemanticCritChanceAliasIsRecognizedWithoutOcrAliases() {
        assertEquals(AffixStat.HUNTER_CRIT_CHANCE, AffixStat.fromLabel("暴击率").orElseThrow());
        assertTrue(AffixStat.fromLabel("旅猎暴击卒").isEmpty());
    }

    @Test
    void javaAliasesExactlyMatchTheSharedNonOcrDictionary() throws IOException {
        Path path = Path.of(System.getProperty("travelHunterFixturesDir")).resolve("stat-dictionary.json");
        JsonObject dictionary = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), JsonObject.class);
        JsonObject stats = dictionary.getAsJsonObject("stats");
        for (AffixStat stat : AffixStat.values()) {
            if (stat == AffixStat.OTHER) continue;
            List<String> expected = stats.getAsJsonObject(stat.id()).getAsJsonArray("aliases")
                .asList().stream().map(JsonElement::getAsString).toList();
            assertEquals(expected, stat.aliases(), stat.id());
        }
    }

    private static ParseResult parse(String id) {
        return PARSER.parse(lines(findCase(id)), "minecraft:diamond", source(), false);
    }

    private static JsonObject findCase(String id) {
        for (JsonElement element : root.getAsJsonArray("cases")) {
            JsonObject testCase = element.getAsJsonObject();
            if (testCase.get("id").getAsString().equals(id)) return testCase;
        }
        throw new IllegalArgumentException("Fixture not found: " + id);
    }

    private static List<String> lines(JsonObject testCase) {
        return testCase.getAsJsonArray("lines").asList().stream().map(JsonElement::getAsString).toList();
    }

    private static AccessorySource source() {
        return new AccessorySource("inventory", "玩家物品栏", 4, "物品栏 4");
    }
}
