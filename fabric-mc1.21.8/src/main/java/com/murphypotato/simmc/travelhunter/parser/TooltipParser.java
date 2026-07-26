package com.murphypotato.simmc.travelhunter.parser;

import com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint;
import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TooltipParser {
    private static final Pattern COMPLETE_TITLE = Pattern.compile(
        "^(?<name>.+?)『(?<slot>主戒指|副戒指|主护符|副护符)』\\s*(?<level>\\+[0-9]+)$"
    );
    private static final Pattern SLOT_IN_TITLE = Pattern.compile("『(?<slot>主戒指|副戒指|主护符|副护符)』");
    private static final Pattern TITLE_LEVEL = Pattern.compile("\\+(?<level>[0-9]+)$");
    private static final Pattern AFFIX_LINE = Pattern.compile(
        "^\\s*『(?<label>[^』]+)』\\s*(?<value>\\+[0-9]+(?:\\.[0-9]+)?)\\s*$"
    );
    private static final Pattern NUMERIC_VALUE = Pattern.compile("^\\+[0-9]+(?:\\.[0-9]+)?$");
    private static final Pattern SUSPICIOUS_COMBAT = Pattern.compile("旅猎|暴击|弓|剑|专精|最终|额外|伤害倍率");

    public ParseResult parse(
        List<String> tooltipLines,
        String itemId,
        AccessorySource source,
        boolean alwaysReview
    ) {
        List<String> lines = tooltipLines == null
            ? List.of()
            : tooltipLines.stream().map(value -> value == null ? "" : value.strip()).toList();
        List<String> reasons = new ArrayList<>();
        List<String> suspiciousLines = new ArrayList<>();

        String title = lines.isEmpty() ? "" : lines.getFirst();
        Matcher completeTitle = COMPLETE_TITLE.matcher(title);
        AccessoryQuality quality = AccessoryQuality.fromTitle(title).orElse(AccessoryQuality.DIM);
        Optional<AccessoryQuality> detectedQuality = AccessoryQuality.fromTitle(title);
        AccessorySlot slot = detectSlot(title).orElse(AccessorySlot.MAIN_RING);
        Integer detectedLevel = detectTitleLevel(title).orElse(null);
        String name = extractName(title);

        if (!completeTitle.matches()) reasons.add("invalid-title-format");
        if (detectedQuality.isEmpty()) reasons.add("missing-title-quality");
        if (detectSlot(title).isEmpty()) reasons.add("missing-title-slot");
        if (detectedLevel == null) reasons.add("missing-title-level");
        if (detectedLevel != null && detectedLevel > quality.maxLevel()) reasons.add("level-out-of-range");

        List<AffixRecord> affixes = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            String line = lines.get(index);
            if (line.isBlank()) continue;
            Matcher matcher = AFFIX_LINE.matcher(line);
            if (!matcher.matches()) {
                if (line.contains("『") || line.contains("』") || line.contains("+") || looksLikeCombat(line)) {
                    reasons.add("invalid-affix-line");
                    suspiciousLines.add(line);
                }
                continue;
            }

            String label = matcher.group("label").strip();
            String numeric = matcher.group("value");
            if (!isValidNumericValue(numeric)) {
                reasons.add("invalid-affix-value");
                suspiciousLines.add(line);
                continue;
            }

            double value;
            try {
                value = Double.parseDouble(numeric.substring(1));
            } catch (NumberFormatException error) {
                reasons.add("invalid-affix-value");
                suspiciousLines.add(line);
                continue;
            }

            Optional<AffixStat> detectedStat = AffixStat.fromLabel(label);
            AffixStat stat = detectedStat.orElse(AffixStat.OTHER);
            String warning = "";
            if (detectedStat.isEmpty() && looksLikeCombat(label)) {
                warning = "疑似战斗词条，必须人工选择正确类型";
                reasons.add("unknown-combat-affix");
                suspiciousLines.add(line);
            } else if (!stat.isWithinAdvisoryRange(value)) {
                warning = "数值超出经验范围 " + stat.advisoryRangeLabel();
                reasons.add("value-outside-advisory-range");
            }

            affixes.add(new AffixRecord(
                UUID.randomUUID().toString(),
                stat,
                value,
                label,
                line,
                warning
            ));
        }

        int levelForDraft = detectedLevel == null ? 0 : detectedLevel;
        int allowedAffixCount = quality.totalAffixSlots(levelForDraft);
        if (affixes.size() > allowedAffixCount) reasons.add("affix-count-over-limit");
        else if (detectedLevel != null && affixes.size() != allowedAffixCount) reasons.add("affix-count-mismatch");
        if (affixes.isEmpty()) reasons.add("missing-affixes");
        if (alwaysReview) reasons.add("always-review-enabled");

        AccessoryRecord draft = new AccessoryRecord(
            UUID.randomUUID().toString(),
            "",
            name,
            slot,
            quality,
            levelForDraft,
            affixes,
            itemId,
            source
        );
        draft = draft.withIdentity(draft.id(), AccessoryFingerprint.compute(draft));

        ParseState state = reasons.isEmpty() ? ParseState.ACCEPTED : ParseState.NEEDS_REVIEW;
        return new ParseResult(
            draft,
            state,
            detectedLevel,
            allowedAffixCount,
            unique(reasons),
            lines,
            unique(suspiciousLines)
        );
    }

    public static boolean isValidNumericValue(String value) {
        return value != null && NUMERIC_VALUE.matcher(value).matches();
    }

    public static boolean looksLikeCombat(String value) {
        return value != null && SUSPICIOUS_COMBAT.matcher(value).find();
    }

    public static boolean mayBeAccessory(List<String> tooltipLines) {
        if (tooltipLines == null || tooltipLines.isEmpty()) return false;
        String title = tooltipLines.getFirst() == null ? "" : tooltipLines.getFirst();
        boolean combatSignal = tooltipLines.stream()
            .skip(1)
            .anyMatch(line -> line != null && looksLikeCombat(line));
        if (combatSignal) return true;
        boolean titleSignal = AccessoryQuality.fromTitle(title).isPresent() || detectSlot(title).isPresent();
        if (!titleSignal) return false;
        return tooltipLines.stream()
            .skip(1)
            .anyMatch(line -> line != null && AFFIX_LINE.matcher(line.strip()).matches());
    }

    private static Optional<AccessorySlot> detectSlot(String title) {
        Matcher matcher = SLOT_IN_TITLE.matcher(title);
        return matcher.find() ? AccessorySlot.fromLabel(matcher.group("slot")) : Optional.empty();
    }

    private static Optional<Integer> detectTitleLevel(String title) {
        Matcher matcher = TITLE_LEVEL.matcher(title);
        if (!matcher.find()) return Optional.empty();
        try {
            return Optional.of(Integer.parseInt(matcher.group("level")));
        } catch (NumberFormatException error) {
            return Optional.empty();
        }
    }

    private static String extractName(String title) {
        int bracket = title.indexOf('『');
        String result = bracket >= 0 ? title.substring(0, bracket) : title;
        return result.strip().isEmpty() ? "未识别饰品" : result.strip();
    }

    private static List<String> unique(List<String> values) {
        return values.stream().distinct().toList();
    }
}
