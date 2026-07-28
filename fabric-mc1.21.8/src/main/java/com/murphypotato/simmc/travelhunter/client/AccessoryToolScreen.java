package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.DamageBreakdown;
import com.murphypotato.simmc.travelhunter.domain.LoadoutResult;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AccessoryToolScreen extends Screen {
    private static final int MARGIN = 8;
    private static final int ROW_HEIGHT = 42;
    private static final int BACKGROUND_COLOR = 0xD010141B;

    private final ClientAccessoryController controller;
    private View view;
    private WeaponMode weapon = WeaponMode.BOW;
    private int reviewPage;
    private int poolPage;
    private int planPage;
    private int tabY;
    private int contentTop;
    private int rowsTop;
    private int pageSize;
    private String lastSignature = "";
    private ItemStack hoveredStack = ItemStack.EMPTY;

    public AccessoryToolScreen(ClientAccessoryController controller) {
        super(Text.literal("旅行猎手饰品工具 v5 Fabric"));
        this.controller = controller;
        this.view = controller.storageCorrupted() || !controller.reviewQueue().isEmpty() ? View.REVIEW : View.POOL;
    }

    @Override
    protected void init() {
        clearChildren();
        boolean narrow = width < 620;
        int toolbarRows = narrow ? 2 : 1;
        addToolbar(narrow);
        tabY = 18 + toolbarRows * 23 + 2;
        addTabs();
        contentTop = tabY + 23;
        rowsTop = contentTop + (view == View.PLAN ? 55 : 41);
        pageSize = Math.max(1, (height - rowsTop - 27) / ROW_HEIGHT);

        switch (view) {
            case REVIEW -> addReviewActions();
            case POOL -> addPoolActions();
            case PLAN -> addPlanActions();
        }
        lastSignature = signature();
    }

    private void addToolbar(boolean narrow) {
        List<ButtonWidget> buttons = new ArrayList<>();
        buttons.add(ButtonWidget.builder(Text.literal("扫描物品栏"), button -> {
            ClientAccessoryController.ScanSummary summary = controller.scanInventory();
            if (summary.needsReview() > 0) view = View.REVIEW;
            clearAndInit();
        }).build());
        ButtonWidget captured = ButtonWidget.builder(Text.literal("扫描已捕获容器"), button -> {
            ClientAccessoryController.ScanSummary summary = controller.scanCapturedContainer();
            if (summary.needsReview() > 0) view = View.REVIEW;
            clearAndInit();
        }).build();
        captured.active = controller.hasCapturedContainer();
        buttons.add(captured);
        ButtonWidget calculate = ButtonWidget.builder(Text.literal(controller.calculating() ? "计算中..." : "计算并替换"), button -> {
            controller.calculateAsync();
            view = View.PLAN;
            clearAndInit();
        }).build();
        calculate.active = !controller.calculating();
        buttons.add(calculate);
        buttons.add(ButtonWidget.builder(Text.literal("始终复核：" + (controller.alwaysReview() ? "开" : "关")), button -> {
            controller.setAlwaysReview(!controller.alwaysReview());
            clearAndInit();
        }).build());

        int columns = narrow ? 2 : 4;
        int buttonWidth = (width - MARGIN * 2 - (columns - 1) * 4) / columns;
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
        int tabWidth = (available - 8) / 3;
        addTabButton(View.REVIEW, "需要复核 " + controller.reviewQueue().size(), MARGIN, tabWidth);
        addTabButton(View.POOL, "待选库 " + controller.accessories().size(), MARGIN + tabWidth + 4, tabWidth);
        addTabButton(View.PLAN, "方案预览", MARGIN + (tabWidth + 4) * 2, tabWidth);
    }

    private void addTabButton(View target, String label, int x, int buttonWidth) {
        ButtonWidget button = ButtonWidget.builder(Text.literal(label), ignored -> {
            view = target;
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
                if (client != null) client.setScreen(new AccessoryEditorScreen(controller, entry.id(), true));
            }).dimensions(width - MARGIN - 76, y + 10, 34, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("丢"), button -> {
                controller.discardReview(entry.id());
                clearAndInit();
            }).dimensions(width - MARGIN - 38, y + 10, 34, 20).build());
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
            addDrawableChild(ButtonWidget.builder(Text.literal("改"), button -> {
                if (client != null) client.setScreen(new AccessoryEditorScreen(controller, item.id(), false));
            }).dimensions(width - MARGIN - 76, y + 10, 34, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("删"), button -> confirmDelete(item))
                .dimensions(width - MARGIN - 38, y + 10, 34, 20).build());
        }
        addPagination(poolPage, pages, page -> {
            poolPage = page;
            clearAndInit();
        });
    }

    private void addPlanActions() {
        int y = contentTop + 17;
        ButtonWidget bow = ButtonWidget.builder(Text.literal("弓套"), button -> {
            weapon = WeaponMode.BOW;
            planPage = 0;
            clearAndInit();
        }).dimensions(width - MARGIN - 100, y, 48, 20).build();
        bow.active = weapon != WeaponMode.BOW;
        addDrawableChild(bow);
        ButtonWidget sword = ButtonWidget.builder(Text.literal("剑套"), button -> {
            weapon = WeaponMode.SWORD;
            planPage = 0;
            clearAndInit();
        }).dimensions(width - MARGIN - 48, y, 48, 20).build();
        sword.active = weapon != WeaponMode.SWORD;
        addDrawableChild(sword);

        Optional<LoadoutResult> result = controller.loadout(weapon);
        if (result.isEmpty()) return;
        int planRowsTop = rowsTop + 9;
        int planPageSize = Math.max(1, (height - planRowsTop - 48) / ROW_HEIGHT);
        int pages = Math.max(1, (AccessorySlot.values().length + planPageSize - 1) / planPageSize);
        planPage = Math.min(planPage, pages - 1);
        int start = planPage * planPageSize;
        int end = Math.min(AccessorySlot.values().length, start + planPageSize);
        for (int index = start; index < end; index++) {
            AccessoryRecord item = result.get().accessories().get(AccessorySlot.values()[index]);
            if (item.isBlank()) continue;
            int yRow = planRowsTop + (index - start) * ROW_HEIGHT;
            addDrawableChild(ButtonWidget.builder(Text.literal("编辑"), button -> {
                if (client != null) client.setScreen(new AccessoryEditorScreen(controller, item.id(), false));
            }).dimensions(width - MARGIN - 46, yRow + 10, 42, 20).build());
        }
        addPagination(planPage, pages, page -> {
            planPage = page;
            clearAndInit();
        });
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
        // Modded render chains may already have applied Minecraft's single-frame blur.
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
            : "需要复核：红色原因必须由玩家确认，不会自动入库";
        int headingWidth = controller.storageCorrupted() ? width - 190 : width - MARGIN * 2;
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(heading, Math.max(40, headingWidth)), MARGIN, contentTop + 23, controller.reviewQueue().isEmpty() ? 0x75D69C : 0xFF7373);
        if (controller.storageCorrupted()) {
            String error = "原文件保持不变：" + controller.storageError();
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(error, width - 190), MARGIN, contentTop + 33, 0xFF9A72);
        }

        List<ReviewEntry> items = controller.reviewQueue();
        int start = Math.min(items.size(), reviewPage * pageSize);
        int end = Math.min(items.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            ReviewEntry entry = items.get(index);
            AccessoryRecord item = entry.result().accessory();
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            drawRowBackground(context, y, index);
            drawItemAndTrackHover(context, item, MARGIN + 5, y + 12, mouseX, mouseY);
            int textX = MARGIN + 27;
            int textWidth = Math.max(40, width - textX - 92);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(item.name() + " · " + item.slot().label() + " · +" + item.level(), textWidth), textX, y + 4, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(String.join("、", entry.result().reasonMessages()), textWidth), textX, y + 16, 0xFF7373);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceLabel(item), textWidth), textX, y + 28, 0x8FA2B8);
        }
    }

    private void renderPool(DrawContext context, int mouseX, int mouseY) {
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth("已确认饰品可随时编辑；同属性但不同来源槽位会分别保留", width - 92), MARGIN, contentTop + 23, 0xB6C5D6);
        List<AccessoryRecord> items = controller.accessories();
        int start = Math.min(items.size(), poolPage * pageSize);
        int end = Math.min(items.size(), start + pageSize);
        for (int index = start; index < end; index++) {
            AccessoryRecord item = items.get(index);
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            drawRowBackground(context, y, index);
            drawItemAndTrackHover(context, item, MARGIN + 5, y + 12, mouseX, mouseY);
            int textX = MARGIN + 27;
            int textWidth = Math.max(40, width - textX - 92);
            String markers = selectionMarkers(item);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(item.name() + " · " + item.slot().label() + " +" + item.level() + markers, textWidth), textX, y + 4, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(affixSummary(item), textWidth), textX, y + 16, 0xE7C766);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceLabel(item), textWidth), textX, y + 28, 0x8FA2B8);
        }
        if (items.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, "扫描后自动入库，或先在“需要复核”中确认", width / 2, rowsTop + 18, 0x8FA2B8);
    }

    private void renderPlan(DrawContext context, int mouseX, int mouseY) {
        Optional<LoadoutResult> optional = controller.loadout(weapon);
        if (optional.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, controller.calculating() ? "正在计算..." : "点击“计算并替换”生成剑套和弓套", width / 2, rowsTop, 0xB6C5D6);
            return;
        }

        LoadoutResult result = optional.get();
        DamageBreakdown damage = result.breakdown();
        int detailWidth = Math.max(100, width - 120);
        String first = "期望 " + format(damage.expected()) + "  非暴击 " + format(damage.nonCrit()) + "  暴击 " + format(damage.crit());
        String second = "Z额外 +" + format(damage.extraDamage()) + "  X旅猎 " + format(damage.hunterMultiplier()) + "  Y专精 " + format(damage.masteryMultiplier());
        String third = "P暴击 " + format(damage.critChance() * 100) + "%  L暴效 " + format(damage.critDamage()) + "  F最终 +" + format(damage.finalDamage()) + "  倍率结算 " + format(damage.baseBeforeCrit());
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(first, detailWidth), MARGIN, contentTop + 21, 0x75D69C);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(second, detailWidth), MARGIN, contentTop + 32, 0xE7C766);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(third, width - MARGIN * 2), MARGIN, contentTop + 43, 0xB6C5D6);
        if (controller.plansDirty()) context.drawTextWithShadow(textRenderer, "饰品库已变化，需要重新计算", MARGIN, rowsTop - 1, 0xFF7373);

        int planRowsTop = rowsTop + 9;
        int planPageSize = Math.max(1, (height - planRowsTop - 48) / ROW_HEIGHT);
        int start = planPage * planPageSize;
        int end = Math.min(AccessorySlot.values().length, start + planPageSize);
        for (int index = start; index < end; index++) {
            AccessorySlot slot = AccessorySlot.values()[index];
            AccessoryRecord item = result.accessories().get(slot);
            int y = planRowsTop + (index - start) * ROW_HEIGHT;
            drawRowBackground(context, y, index);
            int textX = MARGIN + 27;
            int textWidth = Math.max(40, width - textX - (item.isBlank() ? 10 : 55));
            if (!item.isBlank()) drawItemAndTrackHover(context, item, MARGIN + 5, y + 12, mouseX, mouseY);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(slot.label() + "：" + item.name(), textWidth), textX, y + 4, item.isBlank() ? 0x7B8794 : 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(affixSummary(item), textWidth), textX, y + 16, 0xE7C766);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(sourceLabel(item), textWidth), textX, y + 28, 0x8FA2B8);
        }

        List<String> changes = controller.changeLog(weapon);
        int visibleRows = Math.max(0, end - start);
        int logY = planRowsTop + visibleRows * ROW_HEIGHT + 2;
        if (!changes.isEmpty() && logY <= height - 34) {
            String change = "方案变化：" + String.join("；", changes);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(change, width - MARGIN * 2), MARGIN, logY, 0xC7A8FF);
        }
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

    private String selectionMarkers(AccessoryRecord item) {
        boolean bow = controller.selectedBy(item, WeaponMode.BOW);
        boolean sword = controller.selectedBy(item, WeaponMode.SWORD);
        if (bow && sword) return "  [剑/弓共用]";
        if (bow) return "  [弓套]";
        if (sword) return "  [剑套]";
        return "";
    }

    private String sourceLabel(AccessoryRecord item) {
        return controller.sourceLabel(item);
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

    private String signature() {
        return controller.reviewQueue().size() + "|"
            + controller.accessories().size() + "|"
            + controller.status() + "|"
            + controller.calculating() + "|"
            + controller.plansDirty() + "|"
            + controller.alwaysReview() + "|"
            + controller.storageCorrupted() + "|"
            + controller.loadout(WeaponMode.BOW).map(value -> value.breakdown().expected()).orElse(-1.0) + "|"
            + controller.loadout(WeaponMode.SWORD).map(value -> value.breakdown().expected()).orElse(-1.0);
    }

    private void confirmDelete(AccessoryRecord item) {
        if (client == null) return;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) controller.deleteAccessory(item.id());
            client.setScreen(new AccessoryToolScreen(controller));
        }, Text.literal("删除饰品？"), Text.literal(item.name() + " · " + sourceLabel(item))));
    }

    private void confirmClearAll() {
        if (client == null) return;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) controller.clearAll();
            client.setScreen(new AccessoryToolScreen(controller));
        }, Text.literal("清空全部饰品？"), Text.literal("待选库、复核队列和当前方案都会被清空，数据文件会立即写入空库。")));
    }

    private void confirmStorageReset() {
        if (client == null) return;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) controller.resetCorruptStorage();
            client.setScreen(new AccessoryToolScreen(controller));
        }, Text.literal("备份并重建饰品库？"), Text.literal("损坏原文件会先复制为 .bak，然后建立空库。未确认前不会覆盖原文件。")));
    }

    private static String format(double value) {
        return BigDecimal.valueOf(value).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private enum View {
        REVIEW,
        POOL,
        PLAN
    }

    @FunctionalInterface
    private interface PageChange {
        void apply(int page);
    }
}
