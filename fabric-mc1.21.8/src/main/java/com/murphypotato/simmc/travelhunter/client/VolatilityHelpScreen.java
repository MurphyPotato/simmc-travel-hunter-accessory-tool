package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.LoadoutAnalysis;
import com.murphypotato.simmc.travelhunter.domain.StabilityProfile;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.math.BigDecimal;
import java.util.List;

public final class VolatilityHelpScreen extends Screen {
    private final ClientAccessoryController controller;
    private final ToolSession session;

    public VolatilityHelpScreen(ClientAccessoryController controller, ToolSession session) {
        super(Text.literal("波动风险说明"));
        this.controller = controller;
        this.session = session;
    }

    @Override
    protected void init() {
        clearChildren();
        addDrawableChild(ButtonWidget.builder(Text.literal("返回方案"), button -> close())
            .dimensions(Math.max(8, width / 2 - 50), height - 28, 100, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, UiColors.BACKGROUND);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, UiColors.PRIMARY);
        List<String> rules = List.of(
            "波动风险需要下面三项同时达到阈值：",
            "1. 十次攻击零暴击概率 >= 30%",
            "2. 暴击伤害比非暴击高 >= 50%",
            "3. 暴击带来的期望收益占比 >= 5%",
            "高风险：零暴击概率 >= 50%，或期望与 80% 稳定下限差距 >= 15%。",
            "稳定输出：期望至少保留最高方案 95%，且稳定下限至少提高 1%。"
        );
        int y = 38;
        for (String rule : rules) {
            for (OrderedText line : textRenderer.wrapLines(Text.literal(rule), Math.max(120, width - 24))) {
                context.drawTextWithShadow(textRenderer, line, 12, y, UiColors.SECONDARY);
                y += 12;
            }
            y += 2;
        }

        LoadoutAnalysis analysis = controller.analysis(session.weapon()).orElse(null);
        if (analysis != null) {
            StabilityProfile profile = analysis.expectedStability();
            y += 4;
            context.drawTextWithShadow(textRenderer, "当前最高期望方案", 12, y, UiColors.ACCENT);
            y += 15;
            drawMetric(context, y, "十次零暴击", profile.noCritTenProbability(), 0.30);
            y += 14;
            drawMetric(context, y, "暴击相对提升", profile.critLiftRatio(), 0.50);
            y += 14;
            drawMetric(context, y, "暴击期望占比", profile.critDependencyRatio(), 0.05);
            y += 14;
            drawMetric(context, y, "期望与稳定下限差距", profile.stabilityGapRatio(), 0.15);
            if (controller.plansDirty()) {
                y += 14;
                context.drawTextWithShadow(textRenderer, "饰品库已变化，以上数值需要重新计算", 12, y, UiColors.ERROR);
            }
        }
        super.render(context, mouseX, mouseY, delta);
    }

    private void drawMetric(DrawContext context, int y, String label, double value, double threshold) {
        int color = value + 1e-12 >= threshold ? UiColors.WARNING : UiColors.SUCCESS;
        String text = label + " " + percent(value) + " / 阈值 " + percent(threshold)
            + (value + 1e-12 >= threshold ? "（达到）" : "（未达到）");
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(text, width - 24), 12, y, color);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(new AccessoryToolScreen(controller, session));
    }

    private static String percent(double value) {
        return BigDecimal.valueOf(value * 100).setScale(2, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString() + "%";
    }
}
