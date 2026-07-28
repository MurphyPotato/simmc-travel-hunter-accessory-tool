package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.LoadoutResult;
import com.murphypotato.simmc.travelhunter.domain.PlanVariant;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import com.murphypotato.simmc.travelhunter.mixin.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class ContainerHighlightManager {
    private static final int BOW_COLOR = 0xFF45C7F0;
    private static final int SWORD_COLOR = 0xFFFF6B6B;

    private final ClientAccessoryController controller;
    private final Set<Screen> attachedScreens = Collections.newSetFromMap(new WeakHashMap<>());
    private HighlightRequest request;

    public ContainerHighlightManager(ClientAccessoryController controller) {
        this.controller = controller;
    }

    public void attach(Screen screen) {
        if (!(screen instanceof HandledScreen<?> handled)) return;
        if (!attachedScreens.add(screen)) return;
        ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, tickDelta) -> render(handled, context));
        ScreenEvents.remove(screen).register(removed -> {
            if (request != null && request.screen() == removed) request = null;
        });
    }

    public void prepare(
        Screen screen,
        ScreenHandler handler,
        LoadoutResult loadout,
        WeaponMode weapon,
        PlanVariant variant
    ) {
        if (!(screen instanceof HandledScreen<?> handled)) {
            clear();
            return;
        }
        Set<String> selectedFingerprints = new HashSet<>();
        for (AccessoryRecord accessory : loadout.accessories().values()) {
            if (!accessory.isBlank()) selectedFingerprints.add(accessory.fingerprint());
        }

        Map<Integer, String> slotFingerprints = new HashMap<>();
        for (Slot slot : handled.getScreenHandler().slots) {
            if (!slot.isEnabled() || !slot.hasStack()) continue;
            controller.fingerprint(slot.getStack()).ifPresent(fingerprint -> slotFingerprints.put(slot.id, fingerprint));
        }
        HighlightMatcher.Match match = HighlightMatcher.match(selectedFingerprints, slotFingerprints);
        request = new HighlightRequest(
            screen, handler, match.slotIds(), match.foundAccessoryCount(),
            weapon.label().replace("套", "") + "·" + variant.label(), weapon
        );
    }

    public void clear() {
        request = null;
    }

    private void render(HandledScreen<?> screen, DrawContext context) {
        HighlightRequest current = request;
        if (current == null || current.screen() != screen || current.handler() != screen.getScreenHandler()) return;
        HandledScreenAccessor accessor = (HandledScreenAccessor) screen;
        int color = current.weapon() == WeaponMode.BOW ? BOW_COLOR : SWORD_COLOR;
        for (Slot slot : screen.getScreenHandler().slots) {
            if (!current.slotIds().contains(slot.id)) continue;
            drawBorder(context, accessor.travelHunter$getX() + slot.x, accessor.travelHunter$getY() + slot.y, color);
        }

        int width = screen.width;
        String label = "旅行猎手：当前页找到 " + current.foundCount() + "/4（" + current.planLabel() + "）";
        int bannerWidth = Math.min(width - 12, 220);
        int left = (width - bannerWidth) / 2;
        context.fill(left, 3, left + bannerWidth, 17, 0xD010141B);
        context.drawCenteredTextWithShadow(screen.getTextRenderer(), label, width / 2, 6, color);
    }

    private static void drawBorder(DrawContext context, int x, int y, int color) {
        context.fill(x - 2, y - 2, x + 18, y, color);
        context.fill(x - 2, y + 16, x + 18, y + 18, color);
        context.fill(x - 2, y, x, y + 16, color);
        context.fill(x + 16, y, x + 18, y + 16, color);
    }

    private record HighlightRequest(
        Screen screen,
        ScreenHandler handler,
        Set<Integer> slotIds,
        int foundCount,
        String planLabel,
        WeaponMode weapon
    ) {
    }
}
