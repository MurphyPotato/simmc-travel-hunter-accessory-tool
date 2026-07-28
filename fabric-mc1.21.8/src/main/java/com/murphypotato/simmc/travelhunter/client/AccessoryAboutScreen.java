package com.murphypotato.simmc.travelhunter.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.List;

public final class AccessoryAboutScreen extends Screen {
    public static final String ISSUES_URL = "https://github.com/MurphyPotato/simmc-travel-hunter-accessory-tool/issues";
    private static final List<String> STATEMENTS = List.of(
        "MurphyPotato 制作的非官方玩家工具，与 simMC、Mojang、Microsoft 无官方关联。",
        "模组不收集、上传或向作者传输个人信息、物品数据、服务器地址、玩家名或 UUID。",
        "模组不包含网络请求、遥测或服务端入口，只读取客户端当前可见物品的名称与 tooltip。",
        "本地文件只保存解析后的饰品字段、物品注册 ID 与来源槽位，不保存完整 NBT 或 tooltip。",
        "点击“提交问题”会交给系统默认浏览器打开 GitHub；是否发送内容由玩家自行决定。"
    );

    private final ClientAccessoryController controller;
    private final ToolSession session;

    public AccessoryAboutScreen(ClientAccessoryController controller, ToolSession session) {
        super(Text.literal("关于与反馈"));
        this.controller = controller;
        this.session = session;
    }

    @Override
    protected void init() {
        clearChildren();
        int y = height - 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("返回工具"), button -> close())
            .dimensions(width / 2 - 104, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("提交问题"), button ->
            Util.getOperatingSystem().open(ISSUES_URL)
        ).dimensions(width / 2 + 4, y, 100, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, UiColors.BACKGROUND);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, UiColors.PRIMARY);
        context.drawCenteredTextWithShadow(textRenderer, "v5 Fabric RC5 · Minecraft 1.21.8", width / 2, 28, UiColors.MUTED);
        int maxWidth = Math.max(120, width - 40);
        int y = 52;
        for (String statement : STATEMENTS) {
            List<OrderedText> lines = textRenderer.wrapLines(Text.literal(statement), maxWidth);
            for (OrderedText line : lines) {
                context.drawTextWithShadow(textRenderer, line, 20, y, UiColors.SECONDARY);
                y += 12;
            }
            y += 5;
        }
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(ISSUES_URL, maxWidth), 20, y, UiColors.ACCENT);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(new AccessoryToolScreen(controller, session));
    }
}
