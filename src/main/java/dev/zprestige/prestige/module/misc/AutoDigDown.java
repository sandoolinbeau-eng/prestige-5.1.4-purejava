package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** Auto Dig Down: mines the block under the player until the configured target Y is reached. */
public class AutoDigDown extends Module {
    private IntSetting targetY;
    private IntSetting delay;
    private BoolSetting selectTool;
    private long last;

    public AutoDigDown() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        targetY = add(new IntSetting("Target Y", 0, -64, 320));
        delay = add(new IntSetting("Delay", 60, 0, 500));
        selectTool = add(new BoolSetting("Auto Tool", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.player.getBlockY() <= targetY.getValue()) return;
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        BlockPos below = mc.player.getBlockPos().down();
        var state = mc.world.getBlockState(below);
        if (state.isAir()) return;
        if (!state.getFluidState().isEmpty() || !ModuleSupport.canBreak(below)) return;
        if (ModuleSupport.breakBlock(below, Direction.UP, selectTool.getValue())) last = now;
    }
}
