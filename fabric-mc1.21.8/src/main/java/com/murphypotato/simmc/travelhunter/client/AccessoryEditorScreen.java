package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AccessoryEditorScreen extends Screen {
    private static final int BACKGROUND_COLOR = 0xD010141B;

    private final ClientAccessoryController controller;
    private final ToolSession session;
    private final String targetId;
    private final boolean reviewMode;
    private final AccessoryRecord original;
    private final List<AffixDraft> affixes = new ArrayList<>();
    private final String reviewReasons;

    private AccessorySlot slot;
    private AccessoryQuality quality;
    private TextFieldWidget nameField;
    private TextFieldWidget levelField;
    private String draftName;
    private String draftLevel;
    private int affixPage;
    private int affixPageSize;
    private int affixRowsTop;
    private String errorMessage = "";

    public AccessoryEditorScreen(ClientAccessoryController controller, ToolSession session, String targetId, boolean reviewMode) {
        super(Text.literal(reviewMode ? "复核饰品" : "编辑饰品"));
        this.controller = controller;
        this.session = session;
        this.targetId = targetId;
        this.reviewMode = reviewMode;
        ReviewEntry review = reviewMode ? controller.findReview(targetId).orElseThrow() : null;
        this.original = reviewMode ? review.result().accessory() : controller.findAccessory(targetId).orElseThrow();
        this.reviewReasons = reviewMode ? String.join("、", review.result().reasonMessages()) : "";
        this.slot = original.slot();
        this.quality = original.quality();
        this.draftName = original.name();
        this.draftLevel = Integer.toString(original.level());
        for (AffixRecord affix : original.affixes()) affixes.add(new AffixDraft(affix));
    }

    @Override
    protected void init() {
        clearChildren();
        int margin = 10;
        int usableWidth = width - margin * 2;

        nameField = new TextFieldWidget(textRenderer, margin + 42, 24, Math.max(90, usableWidth - 170), 20, Text.literal("饰品名称"));
        nameField.setMaxLength(200);
        nameField.setText(draftName);
        nameField.setChangedListener(value -> draftName = value);
        addDrawableChild(nameField);

        levelField = new TextFieldWidget(textRenderer, width - margin - 55, 24, 55, 20, Text.literal("强化等级"));
        levelField.setMaxLength(3);
        levelField.setText(draftLevel);
        levelField.setTextPredicate(text -> text.isEmpty() || text.matches("[0-9]{1,3}"));
        levelField.setChangedListener(value -> draftLevel = value);
        addDrawableChild(levelField);

        int half = (usableWidth - 4) / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("品质：" + quality.label()), button -> {
            quality = next(quality);
            button.setMessage(Text.literal("品质：" + quality.label()));
        }).dimensions(margin, 49, half, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("部位：" + slot.label()), button -> {
            slot = next(slot);
            button.setMessage(Text.literal("部位：" + slot.label()));
        }).dimensions(margin + half + 4, 49, half, 20).build());

        affixRowsTop = 91;
        affixPageSize = Math.max(1, (height - affixRowsTop - 38) / 28);
        int pageCount = Math.max(1, (affixes.size() + affixPageSize - 1) / affixPageSize);
        affixPage = Math.min(affixPage, pageCount - 1);
        int start = affixPage * affixPageSize;
        int end = Math.min(affixes.size(), start + affixPageSize);
        for (int index = start; index < end; index++) addAffixRow(index, affixes.get(index));

        int bottomY = height - 25;
        addDrawableChild(ButtonWidget.builder(Text.literal("+ 词条"), button -> {
            affixes.add(AffixDraft.empty());
            affixPage = (affixes.size() - 1) / affixPageSize;
            clearAndInit();
        }).dimensions(margin, bottomY, 64, 20).build());

        int pageButtonWidth = 34;
        if (pageCount > 1) {
            ButtonWidget previous = ButtonWidget.builder(Text.literal("<"), button -> {
                affixPage--;
                clearAndInit();
            }).dimensions(margin + 69, bottomY, pageButtonWidth, 20).build();
            previous.active = affixPage > 0;
            addDrawableChild(previous);
            ButtonWidget next = ButtonWidget.builder(Text.literal(">"), button -> {
                affixPage++;
                clearAndInit();
            }).dimensions(margin + 107, bottomY, pageButtonWidth, 20).build();
            next.active = affixPage + 1 < pageCount;
            addDrawableChild(next);
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("取消"), button -> close())
            .dimensions(width - margin - 154, bottomY, 72, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(reviewMode ? "确认入库" : "保存修改"), button -> save())
            .dimensions(width - margin - 78, bottomY, 78, 20).build());
    }

    private void addAffixRow(int index, AffixDraft draft) {
        int margin = 10;
        int y = affixRowsTop + (index - affixPage * affixPageSize) * 28;
        int usable = width - margin * 2;
        int statWidth = Math.min(142, Math.max(96, usable * 30 / 100));
        int valueWidth = Math.min(74, Math.max(54, usable * 16 / 100));
        int deleteWidth = 36;
        int labelWidth = usable - statWidth - valueWidth - deleteWidth - 12;

        TextFieldWidget label = new TextFieldWidget(textRenderer, margin + statWidth + 4, y, labelWidth, 20, Text.literal("词条名称"));
        label.setMaxLength(100);
        label.setText(draft.label);
        label.setChangedListener(value -> draft.label = value);
        addDrawableChild(label);

        TextFieldWidget value = new TextFieldWidget(textRenderer, margin + statWidth + labelWidth + 8, y, valueWidth, 20, Text.literal("词条值"));
        value.setMaxLength(20);
        value.setText(draft.valueText);
        value.setTextPredicate(text -> text.isEmpty() || text.matches("\\+?[0-9]*(?:\\.[0-9]*)?"));
        value.setChangedListener(text -> draft.valueText = text);
        addDrawableChild(value);

        addDrawableChild(ButtonWidget.builder(Text.literal(draft.stat.label()), button -> {
            AffixStat before = draft.stat;
            draft.stat = next(draft.stat);
            if (draft.label.isBlank() || draft.label.equals(before.label())) {
                draft.label = draft.stat.label();
                label.setText(draft.label);
            }
            button.setMessage(Text.literal(draft.stat.label()));
        }).dimensions(margin, y, statWidth, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("删"), button -> {
            affixes.remove(index);
            clearAndInit();
        }).dimensions(width - margin - deleteWidth, y, deleteWidth, 20).build());
    }

    private void save() {
        errorMessage = "";
        String name = draftName.strip();
        if (name.isEmpty()) {
            errorMessage = "饰品名称不能为空";
            return;
        }

        int level;
        try {
            level = Integer.parseInt(draftLevel);
        } catch (NumberFormatException error) {
            errorMessage = "强化等级必须是整数";
            return;
        }
        if (level < 0 || level > quality.maxLevel()) {
            errorMessage = "该品质强化等级必须在 0-" + quality.maxLevel() + " 之间";
            return;
        }

        List<AffixRecord> parsedAffixes = new ArrayList<>();
        for (int index = 0; index < affixes.size(); index++) {
            AffixDraft draft = affixes.get(index);
            double value;
            try {
                String numeric = draft.valueText.startsWith("+") ? draft.valueText.substring(1) : draft.valueText;
                value = Double.parseDouble(numeric);
            } catch (NumberFormatException error) {
                errorMessage = "第 " + (index + 1) + " 条词条数值无效";
                return;
            }
            String label = draft.label.strip();
            if (label.isEmpty()) label = draft.stat.label();
            parsedAffixes.add(new AffixRecord(draft.id, draft.stat, value, label, draft.rawText, ""));
        }

        AccessoryRecord edited = original.withEditedFields(name, slot, quality, level, parsedAffixes);
        if (reviewMode) controller.confirmReview(targetId, edited);
        else controller.updateAccessory(edited);
        if (client != null) client.setScreen(new AccessoryToolScreen(controller, session));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Modded render chains may already have applied Minecraft's single-frame blur.
        context.fill(0, 0, width, height, BACKGROUND_COLOR);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "名称", 10, 30, 0xB8C7D9);
        context.drawTextWithShadow(textRenderer, "+", width - 70, 30, 0xB8C7D9);
        context.drawTextWithShadow(textRenderer, "词条 " + affixes.size() + " / 当前规则 " + quality.totalAffixSlots(parseLevelOrZero()), 10, 78, 0xE6C55A);
        String source = original.source().containerTitle() + " · " + original.source().slotLabel();
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(source, Math.max(80, width - 180)), 150, 78, 0x8FA2B8);
        String bottomMessage = !errorMessage.isEmpty() ? errorMessage : reviewReasons;
        if (!bottomMessage.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(bottomMessage, width - 20), width / 2, height - 36, 0xFF6B6B);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(new AccessoryToolScreen(controller, session));
    }

    private int parseLevelOrZero() {
        if (draftLevel == null || draftLevel.isEmpty()) return 0;
        try {
            return Integer.parseInt(draftLevel);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static AccessoryQuality next(AccessoryQuality current) {
        AccessoryQuality[] values = AccessoryQuality.values();
        return values[(current.ordinal() + 1) % values.length];
    }

    private static AccessorySlot next(AccessorySlot current) {
        AccessorySlot[] values = AccessorySlot.values();
        return values[(current.ordinal() + 1) % values.length];
    }

    private static AffixStat next(AffixStat current) {
        AffixStat[] values = AffixStat.values();
        return values[(current.ordinal() + 1) % values.length];
    }

    private static String format(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static final class AffixDraft {
        private final String id;
        private final String rawText;
        private AffixStat stat;
        private String label;
        private String valueText;

        private AffixDraft(AffixRecord source) {
            this.id = source.id();
            this.rawText = source.rawText();
            this.stat = source.stat();
            this.label = source.label();
            this.valueText = "+" + format(source.value());
        }

        private AffixDraft(String id, AffixStat stat, String label, String valueText, String rawText) {
            this.id = id;
            this.stat = stat;
            this.label = label;
            this.valueText = valueText;
            this.rawText = rawText;
        }

        private static AffixDraft empty() {
            return new AffixDraft(UUID.randomUUID().toString(), AffixStat.OTHER, "原版/其他词条", "+0", "");
        }
    }
}
