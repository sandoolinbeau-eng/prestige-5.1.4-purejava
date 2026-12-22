package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.EnumSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.TextSetting;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Auto Rtp: repeats the configured RTP command after a delay. In "Dig" mode it first digs straight
 * down to the configured Y level, then runs the RTP command, and repeats.
 */
public class AutoRtp extends Module {
    private EnumSetting mode;
    private IntSetting delay;
    private TextSetting command;
    private IntSetting digY;
    private BoolSetting requireOnGround;
    private long next;

    public AutoRtp() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        mode = add(new EnumSetting("Mode", "RTP", new String[]{"RTP", "Dig"}));
        delay = add(new IntSetting("Delay", 15, 3, 300));
        command = add(new TextSetting("Command", "rtp", "rtp"));
        digY = add(new IntSetting("Dig Y", -59, -64, 100));
        requireOnGround = add(new BoolSetting("Require On Ground", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.currentScreen != null) return;
        if (mode.getValue().equals("Dig") && mc.player.getBlockY() > digY.getValue()) {
            if (requireOnGround.getValue() && !mc.player.isOnGround()) return;
            BlockPos below = mc.player.getBlockPos().down();
            if (ModuleSupport.canBreak(below)) ModuleSupport.breakBlock(below, Direction.UP, true);
            return;
        }
        long now = ModuleSupport.now();
        if (next == 0) next = now + delay.getValue() * 1000L;
        if (now < next) return;
        if (requireOnGround.getValue() && !mc.player.isOnGround()) return;
        ModuleSupport.sendCommand(command.getValue());
        next = now + delay.getValue() * 1000L;
    }
}
