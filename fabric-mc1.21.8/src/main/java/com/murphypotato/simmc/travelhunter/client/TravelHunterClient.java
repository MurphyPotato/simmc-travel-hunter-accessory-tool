package com.murphypotato.simmc.travelhunter.client;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

public final class TravelHunterClient implements ClientModInitializer {
    private static final String OPEN_KEY = "key.simmc_travel_hunter_accessory_tool.open";
    private static final String KEY_CATEGORY = "key.categories.simmc_travel_hunter_accessory_tool";

    private KeyBinding openKey;
    private ClientAccessoryController controller;
    private ContainerHighlightManager highlighter;
    private final ToolPreviewSelection previewSelection = new ToolPreviewSelection();

    @Override
    public void onInitializeClient() {
        MinecraftClient client = MinecraftClient.getInstance();
        controller = new ClientAccessoryController(client);
        highlighter = new ContainerHighlightManager(controller);
        controller.setGuidanceInvalidator(highlighter::endGuidance);
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            OPEN_KEY,
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_0,
            KEY_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(ignored -> controller.close());
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((current, world) -> {
            highlighter.endGuidance();
            controller.resetClientSession();
        });
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            controller.recordBlockInteraction(world, hitResult);
            return ActionResult.PASS;
        });
        registerScreenKeyHandler();
        registerClientCommand();
    }

    private void onEndTick(MinecraftClient client) {
        controller.onClientTick();
        while (openKey.wasPressed()) {
            if (client.currentScreen == null) {
                controller.scanInventory();
                openTool(client, ToolSession.world(highlighter, previewSelection));
            }
        }
    }

    private void registerScreenKeyHandler() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof HandledScreen<?> handled) controller.observeHandledScreen(handled);
            highlighter.attach(screen);
            ScreenKeyboardEvents.allowKeyPress(screen).register((current, keyCode, scanCode, modifiers) -> {
                if (!openKey.matchesKey(keyCode, scanCode)) return true;
                if (current instanceof AccessoryToolScreen || current instanceof AccessoryEditorScreen) return true;
                if (current instanceof HandledScreen<?> handled) {
                    if (!handled.getScreenHandler().getCursorStack().isEmpty()) {
                        client.inGameHud.setOverlayMessage(Text.literal("请先放下鼠标上的物品再打开工具"), false);
                        return false;
                    }
                    ToolSession session = ToolSession.handled(handled, highlighter, previewSelection);
                    if (current instanceof InventoryScreen) {
                        controller.scanInventory();
                    } else {
                        controller.captureContainer(handled);
                        controller.scanCapturedContainer();
                    }
                    client.execute(() -> openTool(client, session));
                    return false;
                }
                return true;
            });
        });
    }

    private void registerClientCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("travelhunteraccessories")
                .executes(context -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    client.execute(() -> {
                        controller.scanInventory();
                        openTool(client, ToolSession.world(highlighter, previewSelection));
                    });
                    return Command.SINGLE_SUCCESS;
                }))
        );
    }

    private void openTool(MinecraftClient client, ToolSession session) {
        Screen current = client.currentScreen;
        if (current instanceof AccessoryToolScreen || current instanceof AccessoryEditorScreen) return;
        client.setScreen(new AccessoryToolScreen(controller, session));
    }
}
