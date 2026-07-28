package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessoryScore;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.DamageBreakdown;
import com.murphypotato.simmc.travelhunter.domain.LoadoutAnalysis;
import com.murphypotato.simmc.travelhunter.domain.LoadoutResult;
import com.murphypotato.simmc.travelhunter.domain.PlanVariant;
import com.murphypotato.simmc.travelhunter.domain.RiskLevel;
import com.murphypotato.simmc.travelhunter.domain.StabilityProfile;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class AccessoryToolScreen extends Screen {
    private static final int MARGIN = 8;
    private static final int ROW_HEIGHT = 56;
    private static final int BACKGROUND_COLOR = 0xD010141B;

    private final ClientAccessoryController controller;
    private final ToolSession session;
    private ToolSession.View view;
    private WeaponMode weapon;
    private int reviewPage;
    private int poolPage;
    private int planPage;
    private int tabY;
    private int contentTop;
    private int rowsTop;
    private int pageSize;
    private String lastSignature = "";
    private ItemStack hoveredStack = ItemStack.EMPTY;

    public AccessoryToolScreen(ClientAccessoryController controller, ToolSession session) {
        super(Text.literal("旅行猎手饰品工具 v5 Fabric RC4"));
        this.controller = controller;
        this.session = session;
        session.initializeView(controller.storageCorrupted() || !controller.reviewQueue().isEmpty());
        this.view = session.view();
        this.weapon = session.weapon();
    }

    @Override
    protected void init() {
        clearChildren();
        normalizeVariant();
        int toolbarColumns = width >= 760 ? 6 : width >= 300 ? 3 : 2;
        int toolbarRows = (6 + toolbarColumns - 1) / toolbarColumns;
        addToolbar(toolbarColumns);
        tabY = 18 + toolbarRows * 23 + 2;
        addTabs();
        contentTop = tabY + 23;
        rowsTop = contentTop + (view == ToolSession.View.PLAN ? 94 : 43);
        int bottomReserve = view == ToolSession.View.PLAN ? 2 : 27;
        pageSize = Math.max(1, (height - rowsTop - bottomReserve) / ROW_HEIGHT);

        switch (view) {
            case REVIEW -> addReviewActions();
            case POOL -> addPoolActions();
            case PLAN -> addPlanActions();
        }
        lastSignature = signature();
    }

    private void addToolbar(int columns) {
        List<ButtonWidget> buttons = new ArrayList<>();
        buttons.add(ButtonWidget.builder(Text.literal(session.returnButtonLabel()), button -> {
            if (client != null) session.returnToOrigin(client, controller);
        }).build());
        buttons.add(ButtonWidget.builder(Text.literal("扫描物品栏"), button -> {
            ClientAccessoryController.ScanSummary summary = controller.scanInventory();
            if (summary.needsReview() > 0) setView(ToolSession.View.REVIEW);
            clearAndInit();
        }).build());
        ButtonWidget captured = ButtonWidget.builder(Text.literal("扫描当前容器"), button -> {
            ClientAccessoryController.ScanSummary summary = controller.scanCapturedContainer();
            if (summary.needsReview() > 0) setView(ToolSession.View.REVIEW);
            clearAndInit();
        }).build();
        captured.active = controller.hasCapturedContainer();
        buttons.add(captured);
        ButtonWidget calculate = ButtonWidget.builder(
            Text.literal(controller.calculating() ? "计算中..." : "计算并替换"),
            button -> {
                controller.calculateAsync();
                setView(ToolSession.View.PLAN);
                clearAndInit();
            }
        ).build();
        calculate.active = !controller.calculating();
        buttons.add(calculate);
        buttons.add(ButtonWidget.builder(Text.literal("始终复核：" + (controller.alwaysReview() ? "开" : "关")), button -> {
            controller.setAlwaysReview(!controller.alwaysReview());
            clearAndInit();
        }).build());
        buttons.add(ButtonWidget.builder(Text.literal("使用说明"), button -> {
            if (client != null) client.setScreen(new AccessoryHelpScreen(controller, session));
        }).build());

        int buttonWidth = Math.max(48, (width - MARGIN * 2 - (columns - 1) * 4) / columns);
        for (int index = 0; index < buttons.size(); index++) {
            int row = index / columns;
            int column = index % columns;
            ButtonWidget button = buttons.get(index);
            button.setDimensionsAndPosition(buttonWidth, 20, MARGIN + column * (buttonWidth + 4), 18 + row * 23);
            addDrawableChild(button);
        }
    }

    private void addTabs() {
        int available = width - MARGIN * 2;
        int tabWidth = Math.max(42, (available - 8) / 3);
        addTabButton(ToolSession.View.REVIEW, "需要复核 " + controller.reviewQueue().size(), MARGIN, tabWidth);
        addTabButton(ToolSession.View.POOL, "待选库 " + controller.accessories().size(), MARGIN + tabWidth + 4, tabWidth);
        addTabButton(ToolSession.View.PLAN, "方案预览", MARGIN + (tabWidth + 4) * 2, tabWidth);
    }

    private void addTabButton(ToolSession.View target, String label, int x, int buttonWidth) {
        ButtonWidget button = ButtonWidget.builder(Text.literal(label), ignored -> {
            setView(target);
            clearAndInit();
        }).dimensions(x, tabY, buttonWidth, 20).build();
        button.active = view != target;
        addDrawableChild(button);
    }

    private void addReviewActions() {
        if (controller.storageCorrupted()) {
            addDrawableChild(ButtonWidget.builder(Text.literal("备份损坏文件并重建空库"), button -> confirmStorageReset())
                .dimensions(width - MARGIN - 170, contentTop + 17, 170, 20).build());
        }

        List<ReviewEntry> items = controller.reviewQueue();
        int pages = pageCount(items.size());
        reviewPage = Math.min(reviewPage, pages - 1);
        int start = reviewPage * pageSize;
        int end = Math.min(items.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            ReviewEntry entry = items.get(index);
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            addDrawableChild(ButtonWidget.builder(Text.literal("改"), button -> {
                if (client != null) client.setScreen(new AccessoryEditorScreen(controller, session, entry.id(), true));
            }).dimensions(width - MARGIN - 76, y + 18, 34, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("丢"), button -> {
                controller.discardReview(entry.id());
                clearAndInit();
            }).dimensions(width - MARGIN - 38, y + 18, 34, 20).build());
        }
        addPagination(reviewPage, pages, page -> {
            reviewPage = page;
            clearAndInit();
        });
    }

    private void addPoolActions() {
        ButtonWidget clear = ButtonWidget.builder(Text.literal("清空全部"), button -> confirmClearAll())
            .dimensions(width - MARGIN - 76, contentTop + 17, 76, 20).build();
        clear.active = !controller.accessories().isEmpty() || !controller.reviewQueue().isEmpty();
        addDrawableChild(clear);

        List<AccessoryRecord> items = controller.accessories();
        int pages = pageCount(items.size());
        poolPage = Math.min(poolPage, pages - 1);
        int start = poolPage * pageSize;
        int end = Math.min(items.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            AccessoryRecord item = items.get(index);
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            addDrawableChild(ButtonWidget.builder(Text.literal("改"), button -> openEditor(item))
                .dimensions(width - MARGIN - 116, y + 18, 34, 20).build());
            ButtonWidget score = ButtonWidget.builder(Text.literal("评分"), button -> openScore(item))
                .dimensions(width - MARGIN - 78, y + 18, 40, 20).build();
            score.active = controller.scoresReady();
            addDrawableChild(score);
            addDrawableChild(ButtonWidget.builder(Text.literal("删"), button -> confirmDelete(item))
                .dimensions(width - MARGIN - 34, y + 18, 30, 20).build());
        }
        addPagination(poolPage, pages, page -> {
            poolPage = page;
            clearAndInit();
        });
    }

    private void addPlanActions() {
        int y = contentTop + 17;
        boolean hasStable = hasStableVariant();
        if (hasStable) {
            ButtonWidget expected = ButtonWidget.builder(Text.literal("最高期望"), button -> {
                session.setVariant(PlanVariant.EXPECTED);
                planPage = 0;
                clearAndInit();
            }).dimensions(MARGIN, y, 56, 20).build();
            expected.active = session.variant() != PlanVariant.EXPECTED;
            addDrawableChild(expected);

            ButtonWidget stable = ButtonWidget.builder(Text.literal("稳定输出"), button -> {
                session.setVariant(PlanVariant.STABLE);
                planPage = 0;
                clearAndInit();
            }).dimensions(MARGIN + 60, y, 56, 20).build();
            stable.active = session.variant() != PlanVariant.STABLE;
            addDrawableChild(stable);
        }

        ButtonWidget bow = ButtonWidget.builder(Text.literal("弓套"), button -> switchWeapon(WeaponMode.BOW))
            .dimensions(width - MARGIN - 92, y, 44, 20).build();
        bow.active = weapon != WeaponMode.BOW;
        addDrawableChild(bow);
        ButtonWidget sword = ButtonWidget.builder(Text.literal("剑套"), button -> switchWeapon(WeaponMode.SWORD))
            .dimensions(width - MARGIN - 44, y, 44, 20).build();
        sword.active = weapon != WeaponMode.SWORD;
        addDrawableChild(sword);

        Optional<LoadoutResult> result = controller.loadout(weapon, session.variant());
        if (result.isEmpty()) return;
        int pages = Math.max(1, (AccessorySlot.values().length + pageSize - 1) / pageSize);
        planPage = Math.min(planPage, pages - 1);
        addPlanPagination(pages, y);
        int start = planPage * pageSize;
        int end = Math.min(AccessorySlot.values().length, start + pageSize);
        for (int index = start; index < end; index++) {
            AccessoryRecord item = result.get().accessories().get(AccessorySlot.values()[index]);
            if (item.isBlank()) continue;
            int yRow = rowsTop + (index - start) * ROW_HEIGHT;
            addDrawableChild(ButtonWidget.builder(Text.literal("编辑"), button -> openEditor(item))
                .dimensions(width - MARGIN - 84, yRow + 18, 38, 20).build());
            ButtonWidget score = ButtonWidget.builder(Text.literal("评分"), button -> openScore(item))
                .dimensions(width - MARGIN - 42, yRow + 18, 38, 20).build();
            score.active = controller.scoresReady();
            addDrawableChild(score);
        }
    }

    private void addPlanPagination(int pages, int y) {
        if (pages <= 1) return;
        ButtonWidget previous = ButtonWidget.builder(Text.literal("<"), button -> {
            planPage--;
            clearAndInit();
        }).dimensions(MARGIN + 120, y, 24, 20).build();
        previous.active = planPage > 0;
        addDrawableChild(previous);
        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), button -> {
            planPage++;
            clearAndInit();
        }).dimensions(MARGIN + 148, y, 24, 20).build();
        next.active = planPage + 1 < pages;
        addDrawableChild(next);
    }

    private void addPagination(int page, int pages, PageChange change) {
        if (pages <= 1) return;
        int y = height - 24;
        ButtonWidget previous = ButtonWidget.builder(Text.literal("<"), button -> change.apply(page - 1))
            .dimensions(width / 2 - 48, y, 40, 20).build();
        previous.active = page > 0;
        addDrawableChild(previous);
        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), button -> change.apply(page + 1))
            .dimensions(width / 2 + 8, y, 40, 20).build();
        next.active = page + 1 < pages;
        addDrawableChild(next);
    }

    @Override
    public void tick() {
        if (!lastSignature.equals(signature())) clearAndInit();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, BACKGROUND_COLOR);
        hoveredStack = ItemStack.EMPTY;
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 5, 0xFFFFFF);
        String status = controller.status();
        int statusColor = controller.storageCorrupted() ? 0xFF6B6B : 0xAFC4D9;
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(status, width - MARGIN * 2), MARGIN, contentTop + 3, statusColor);

        switch (view) {
            case REVIEW -> renderReviews(context, mouseX, mouseY);
            case POOL -> renderPool(context, mouseX, mouseY);
            case PLAN -> renderPlan(context, mouseX, mouseY);
        }
        super.render(context, mouseX, mouseY, delta);
        if (!hoveredStack.isEmpty()) context.drawItemTooltip(textRenderer, hoveredStack, mouseX, mouseY);
    }

    private void renderReviews(DrawContext context, int mouseX, int mouseY) {
        String heading = controller.reviewQueue().isEmpty()
            ? "没有待复核项目"
            : "红色原因必须由玩家确认，异常饰品不会自动入库";
        int headingWidth = controller.storageCorrupted() ? width - 190 : width - MARGIN * 2;
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(heading, Math.max(40, headingWidth)), MARGIN, contentTop + 23, controller.reviewQueue().isEmpty() ? 0x75D69C : 0xFF7373);

        List<ReviewEntry> items = controller.reviewQueue();
        int start = Math.min(items.size(), reviewPage * pageSize);
        int end = Math.min(items.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            ReviewEntry entry = items.get(index);
            AccessoryRecord item = entry.result().accessory();
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            drawRowBackground(context, y, index);
            drawItemAndTrackHover(context, item, MARGIN + 5, y + 19, mouseX, mouseY);
            int textX = MARGIN + 27;
            int textWidth = Math.max(40, width - textX - 92);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(item.name() + " · " + item.slot().label() + " · +" + item.level(), textWidth), textX, y + 4, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(String.join("、", entry.result().reasonMessages()), textWidth), textX, y + 17, 0xFF7373);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(affixSummary(item), textWidth), textX, y + 30, 0xE7C766);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceLabel(item), textWidth), textX, y + 43, 0x8FA2B8);
        }
    }

    private void renderPool(DrawContext context, int mouseX, int mouseY) {
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth("已确认饰品；计算后可查看剑/弓动态评分", width - 92), MARGIN, contentTop + 23, 0xB6C5D6);
        List<AccessoryRecord> items = controller.accessories();
        int start = Math.min(items.size(), poolPage * pageSize);
        int end = Math.min(items.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            AccessoryRecord item = items.get(index);
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            drawRowBackground(context, y, index);
            drawItemAndTrackHover(context, item, MARGIN + 5, y + 19, mouseX, mouseY);
            int textX = MARGIN + 27;
            int textWidth = Math.max(40, width - textX - 130);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(item.name() + " · " + item.slot().label() + " +" + item.level() + selectionMarker(item), textWidth), textX, y + 4, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(affixSummary(item), textWidth), textX, y + 17, 0xE7C766);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(scoreSummary(item), textWidth), textX, y + 30, controller.scoresReady() ? 0x75D69C : 0xFFB45C);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceLabel(item), textWidth), textX, y + 43, 0x8FA2B8);
        }
        if (items.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "扫描后自动入库，异常项目会进入“需要复核”", width / 2, rowsTop + 18, 0x8FA2B8);
        }
    }

    private void renderPlan(DrawContext context, int mouseX, int mouseY) {
        Optional<LoadoutAnalysis> analysisOptional = controller.analysis(weapon);
        if (analysisOptional.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, controller.calculating() ? "正在计算..." : "点击“计算并替换”生成剑套和弓套", width / 2, rowsTop, 0xB6C5D6);
            return;
        }

        LoadoutAnalysis analysis = analysisOptional.get();
        LoadoutResult result = analysis.result(session.variant());
        DamageBreakdown damage = result.breakdown();
        StabilityProfile stability = analysis.stability(session.variant());
        String first = session.variant().label() + " · 期望 " + format(damage.expected()) + "  非暴击 " + format(damage.nonCrit()) + "  暴击 " + format(damage.crit());
        String second = "暴击率 " + percent(damage.critChance()) + "  十次零暴击 " + percent(stability.noCritTenProbability()) + "  稳定下限 " + format(stability.stableFloor80());
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(first, width - MARGIN * 2), MARGIN, contentTop + 41, 0x75D69C);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(second, width - MARGIN * 2), MARGIN, contentTop + 54, 0xE7C766);

        String riskText = controller.plansDirty()
            ? "饰品库已变化：请重新计算，当前方案和评分已过期"
            : riskText(analysis, stability);
        int riskColor = controller.plansDirty() || analysis.expectedStability().riskLevel() == RiskLevel.HIGH ? 0xFF7373
            : analysis.expectedStability().riskLevel() == RiskLevel.CAUTION || !analysis.expectedStability().warnings().isEmpty()
                ? 0xFFB45C : 0x8FA2B8;
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(riskText, width - MARGIN * 2), MARGIN, contentTop + 67, riskColor);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceGroupSummary(result), width - MARGIN * 2), MARGIN, contentTop + 80, 0xB6C5D6);

        int start = planPage * pageSize;
        int end = Math.min(AccessorySlot.values().length, start + pageSize);
        for (int index = start; index < end; index++) {
            AccessorySlot slot = AccessorySlot.values()[index];
            AccessoryRecord item = result.accessories().get(slot);
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            drawRowBackground(context, y, index);
            int textX = MARGIN + 27;
            int textWidth = Math.max(40, width - textX - (item.isBlank() ? 10 : 98));
            if (!item.isBlank()) drawItemAndTrackHover(context, item, MARGIN + 5, y + 19, mouseX, mouseY);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(slot.label() + "：" + item.name(), textWidth), textX, y + 4, item.isBlank() ? 0x7B8794 : 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(affixSummary(item), textWidth), textX, y + 17, 0xE7C766);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(item.isBlank() ? "评分 0" : currentScoreSummary(item), textWidth), textX, y + 30, 0x75D69C);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceGroupLabel(item) + " · " + sourceLabel(item), textWidth), textX, y + 43, 0x8FA2B8);
        }

        List<String> changes = controller.changeLog(weapon);
        int logY = rowsTop + Math.max(0, end - start) * ROW_HEIGHT + 2;
        if (!changes.isEmpty() && logY <= height - 34) {
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth("方案变化：" + String.join("；", changes), width - MARGIN * 2), MARGIN, logY, 0xC7A8FF);
        }
    }

    private String riskText(LoadoutAnalysis analysis, StabilityProfile current) {
        StabilityProfile expected = analysis.expectedStability();
        if (!expected.warnings().isEmpty()) {
            String warning = String.join("；", expected.warnings());
            if (expected.risky() && analysis.stable().isEmpty()) warning += "；当前仓库没有合适稳定替代";
            return warning;
        }
        if (expected.risky()) {
            return (expected.riskLevel() == RiskLevel.HIGH ? "高波动风险" : "波动提醒")
                + "；当前方案稳定下限 " + format(current.stableFloor80());
        }
        return "未触发低暴击高爆伤风险";
    }

    private String sourceGroupSummary(LoadoutResult result) {
        Map<String, Integer> groups = new LinkedHashMap<>();
        for (AccessoryRecord item : result.accessories().values()) {
            if (!item.isBlank()) groups.merge(sourceGroupLabel(item), 1, Integer::sum);
        }
        if (groups.isEmpty()) return "配装来源：空白方案";
        String joined = groups.entrySet().stream()
            .map(entry -> entry.getKey() + " " + entry.getValue() + "件")
            .reduce((left, right) -> left + "；" + right)
            .orElse("");
        return "配装来源：" + joined;
    }

    private void drawItemAndTrackHover(DrawContext context, AccessoryRecord item, int x, int y, int mouseX, int mouseY) {
        ItemStack stack = controller.displayStack(item);
        if (stack.isEmpty()) return;
        context.drawItem(stack, x, y);
        if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) hoveredStack = stack;
    }

    private void drawRowBackground(DrawContext context, int y, int index) {
        int color = index % 2 == 0 ? 0x8A131820 : 0x8A1A202A;
        context.fill(MARGIN, y, width - MARGIN, y + ROW_HEIGHT - 2, color);
    }

    private String selectionMarker(AccessoryRecord item) {
        return controller.selectedBy(item, session.weapon(), session.variant()) ? " [当前预览]" : "";
    }

    private String scoreSummary(AccessoryRecord item) {
        if (!controller.scoresReady()) return "弓/剑评分待重算";
        return "弓 " + scoreValue(item, WeaponMode.BOW) + " · 剑 " + scoreValue(item, WeaponMode.SWORD);
    }

    private String currentScoreSummary(AccessoryRecord item) {
        if (!controller.scoresReady()) return "评分待重算";
        return weapon.label() + "评分 " + scoreValue(item, weapon);
    }

    private String scoreValue(AccessoryRecord item, WeaponMode mode) {
        Optional<AccessoryScore> score = controller.score(item, mode);
        if (score.isEmpty()) return "--";
        if (!score.get().available()) return "不可用";
        return format(score.get().totalScore()) + "分";
    }

    private String sourceLabel(AccessoryRecord item) {
        return controller.sourceLabel(item);
    }

    private String sourceGroupLabel(AccessoryRecord item) {
        return controller.sourceGroupLabel(item);
    }

    private static String affixSummary(AccessoryRecord item) {
        if (item.affixes().isEmpty()) return "无词条";
        return item.affixes().stream()
            .map(affix -> affix.label() + " +" + format(affix.value()))
            .reduce((left, right) -> left + " · " + right)
            .orElse("无词条");
    }

    private int pageCount(int itemCount) {
        return Math.max(1, (itemCount + pageSize - 1) / pageSize);
    }

    private void normalizeVariant() {
        if (session.variant() == PlanVariant.STABLE && !hasStableVariant()) session.setVariant(PlanVariant.EXPECTED);
    }

    private boolean hasStableVariant() {
        return controller.analysis(weapon).map(value -> value.stable().isPresent()).orElse(false);
    }

    private void switchWeapon(WeaponMode next) {
        weapon = next;
        session.setWeapon(next);
        if (!hasStableVariant()) session.setVariant(PlanVariant.EXPECTED);
        planPage = 0;
        clearAndInit();
    }

    private void setView(ToolSession.View target) {
        view = target;
        session.setView(target);
    }

    private void openEditor(AccessoryRecord item) {
        if (client != null) client.setScreen(new AccessoryEditorScreen(controller, session, item.id(), false));
    }

    private void openScore(AccessoryRecord item) {
        if (client != null) client.setScreen(new AccessoryScoreScreen(controller, session, item.id()));
    }

    private String signature() {
        return controller.reviewQueue().size() + "|"
            + controller.accessories().size() + "|"
            + controller.status() + "|"
            + controller.calculating() + "|"
            + controller.plansDirty() + "|"
            + controller.scoresReady() + "|"
            + controller.alwaysReview() + "|"
            + controller.storageCorrupted() + "|"
            + weapon + "|" + session.variant() + "|"
            + controller.loadout(WeaponMode.BOW).map(value -> value.breakdown().expected()).orElse(-1.0) + "|"
            + controller.loadout(WeaponMode.SWORD).map(value -> value.breakdown().expected()).orElse(-1.0);
    }

    private void confirmDelete(AccessoryRecord item) {
        if (client == null) return;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) controller.deleteAccessory(item.id());
            client.setScreen(new AccessoryToolScreen(controller, session));
        }, Text.literal("删除饰品？"), Text.literal(item.name() + " · " + sourceLabel(item))));
    }

    private void confirmClearAll() {
        if (client == null) return;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) controller.clearAll();
            client.setScreen(new AccessoryToolScreen(controller, session));
        }, Text.literal("清空全部饰品？"), Text.literal("待选库、复核队列和当前方案都会清空，数据文件会立即写入空库。")));
    }

    private void confirmStorageReset() {
        if (client == null) return;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) controller.resetCorruptStorage();
            client.setScreen(new AccessoryToolScreen(controller, session));
        }, Text.literal("备份并重建饰品库？"), Text.literal("损坏原文件会先复制为 .bak，然后建立空库。未确认前不会覆盖原文件。")));
    }

    private static String format(double value) {
        return BigDecimal.valueOf(value).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static String percent(double value) {
        return format(value * 100.0) + "%";
    }

    @Override
    public void close() {
        if (client != null) session.returnToOrigin(client, controller);
    }

    @FunctionalInterface
    private interface PageChange {
        void apply(int page);
    }
}
