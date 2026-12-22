package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.TextSetting;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;

/** Auto Sell: periodically runs the configured /sell command while safely standing still. */
public class AutoSell extends Module {
    private TextSetting command;
    private IntSetting delay;
    private BoolSetting requireOnGround;
    private BoolSetting closeScreen;
    private long next;

    public AutoSell() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        command = add(new TextSetting("Command", "sell all", "sell all"));
        delay = add(new IntSetting("Delay", 10, 1, 300));
        requireOnGround = add(new BoolSetting("Require On Ground", true));
        closeScreen = add(new BoolSetting("No Screen Open", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        long now = ModuleSupport.now();
        if (next == 0) next = now + delay.getValue() * 1000L;
        if (now < next) return;
        if (requireOnGround.getValue() && !mc.player.isOnGround()) return;
        if (closeScreen.getValue() && mc.currentScreen != null) return;
        ModuleSupport.sendCommand(command.getValue());
        next = now + delay.getValue() * 1000L;
    }
}
