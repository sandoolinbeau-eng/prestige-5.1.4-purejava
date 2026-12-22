package dev.zprestige.prestige.ui.mc;

import dev.zprestige.prestige.hud.PureHudOverlay;
import dev.zprestige.prestige.ui.bridge.Bridge;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

/**
 * Client entrypoint: constructs the manifest modules on the first client tick and registers
 * the pure-Java HUD overlay. The ClickGUI itself is opened by the existing menu-key handler
 * (default Right Shift, configurable through the Menu glass module) and rendered by
 * {@link dev.zprestige.prestige.gui.ClickGuiScreen}; module keybinds are handled by the
 * client's MouseManager.
 */
public final class Entry implements ClientModInitializer {
    private boolean bridgeTried;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudRenderCallback.EVENT.register(PureHudOverlay::onHud);
        System.out.println("[prestige] loaded (pure-Java UI, menu key: Right Shift)");
    }

    void tick(MinecraftClient mc) {
        if (!bridgeTried) {
            bridgeTried = true;
            Bridge.bind();
        }
    }
}
