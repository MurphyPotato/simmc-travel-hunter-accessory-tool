package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessoryScorer;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.math.BigDecimal;

public final class AccessoryDetailScreen extends Screen {
    private static final int MARGIN = 10;
    private static final int ROW_HEIGHT = 28;

    private final ClientAccessoryController controller;
    private final ToolSession session;
    private final AccessoryRecord accessory;
    private final WeaponMode mode;
    private int page;
    private int pageSize;
    private int rowsTop;
    private ItemStack hoveredStack = ItemStack.EMPTY;

    public AccessoryDetailScreen(
        ClientAccessoryController controller,
        ToolSession session,
        String accessoryId,
        WeaponMode mode
    ) {
        super(Text.literal("饰品完整详情"));
        this.controller = controller;
        this.session = session;
        this.accessory = controller.findAccessory(accessoryId).orElseThrow();
        this.mode = mode;
    }

    @Override
    protected void init() {
        clearChildren();
        addDrawableChild(ButtonWidget.builder(Text.literal("返回工具"), button -> close())
            .dimensions(MARGIN, 18, 72, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("编辑"), button -> {
            if (client != null) client.setScreen(new AccessoryEditorScreen(controller, session, accessory.id(), false));
        }).dimensions(width - MARGIN - 50, 18, 50, 20).build());

        rowsTop = 92;
        pageSize = Math.max(1, (height - rowsTop - 30) / ROW_HEIGHT);
        int pages = pageCount();
        page = Math.min(page, pages - 1);
        if (pages > 1) {
            ButtonWidget previous = ButtonWidget.builder(Text.literal("<"), button -> {
                page--;
                clearAndInit();
            }).dimensions(width / 2 - 48, height - 24, 40, 20).build();
            previous.active = page > 0;
            addDrawableChild(previous);
            ButtonWidget next = ButtonWidget.builder(Text.literal(">"), button -> {
                page++;
                clearAndInit();
            }).dimensions(width / 2 + 8, height - 24, 40, 20).build();
            next.active = page + 1 < pages;
            addDrawableChild(next);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, UiColors.BACKGROUND);
        hoveredStack = ItemStack.EMPTY;
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 5, UiColors.PRIMARY);
        ItemStack stack = controller.displayStack(accessory);
        if (!stack.isEmpty()) {
            context.drawItem(stack, MARGIN, 48);
            if (mouseX >= MARGIN && mouseX < MARGIN + 18 && mouseY >= 48 && mouseY < 66) hoveredStack = stack;
        }
        String identity = accessory.name() + " · " + accessory.quality().label() + " · "
            + accessory.slot().label() + " · +" + accessory.level();
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(identity, width - 48), 34, 48, UiColors.PRIMARY);
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(controller.sourceLabel(accessory), width - 48), 34, 61, UiColors.MUTED);
        context.drawTextWithShadow(textRenderer, mode == null ? "全部识别词条" : mode.label() + "方案中的词条状态", MARGIN, 78, UiColors.SECONDARY);

        int start = Math.min(accessory.affixes().size(), page * pageSize);
        int end = Math.min(accessory.affixes().size(), start + pageSize);
        for (int index = start; index < end; index++) {
            AffixRecord affix = accessory.affixes().get(index);
            int y = rowsTop + (index - start) * ROW_HEIGHT;
            context.fill(MARGIN, y, width - MARGIN, y + ROW_HEIGHT - 2, index % 2 == 0 ? 0xFF131820 : 0xFF1A202A);
            boolean effective = mode == null ? affix.stat().combat() : AccessoryScorer.isEffective(affix.stat(), mode);
            boolean opposite = mode != null && affix.stat().combat() && !effective;
            int color = effective ? UiColors.PRIMARY : opposite ? UiColors.MUTED : UiColors.DIM;
            context.drawTextWithShadow(textRenderer, affix.label() + " +" + format(affix.value()), MARGIN + 5, y + 4, color);
            String state = effective ? "计入伤害" : opposite ? "本模式不计" : "非伤害词条";
            context.drawTextWithShadow(textRenderer, state, MARGIN + 5, y + 16, color);
        }
        if (accessory.affixes().isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "该饰品没有词条", width / 2, rowsTop + 8, UiColors.MUTED);
        }
        super.render(context, mouseX, mouseY, delta);
        if (!hoveredStack.isEmpty()) context.drawItemTooltip(textRenderer, hoveredStack, mouseX, mouseY);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(new AccessoryToolScreen(controller, session));
    }

    private int pageCount() {
        return Math.max(1, (accessory.affixes().size() + pageSize - 1) / pageSize);
    }

    private static String format(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
