package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Auto Area Miner: captures the player's position when enabled and mines a square area around it,
 * layer by layer from the top down. Only blocks within vanilla reach (~4.5 blocks) are touched.
 */
public class AutoAreaMiner extends Module {
    private IntSetting radius;
    private IntSetting depth;
    private IntSetting delay;
    private BoolSetting autoTool;
    private BlockPos origin;
    private BlockPos target;
    private int layer;
    private int cursorX, cursorZ;
    private long last;

    public AutoAreaMiner() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        radius = add(new IntSetting("Radius", 3, 0, 4));
        depth = add(new IntSetting("Depth", 6, 1, 16));
        delay = add(new IntSetting("Delay", 60, 0, 500));
        autoTool = add(new BoolSetting("Auto Tool", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        origin = null;
        target = null;
        layer = 0;
        cursorX = 0;
        cursorZ = 0;
    }

    private boolean inReach(BlockPos pos) {
        var mc = ModuleSupport.mc();
        return mc.player != null && mc.player.getEyePos().squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 4.5 * 4.5;
    }

    private boolean mineable(BlockPos pos) {
        var mc = ModuleSupport.mc();
        if (!inReach(pos)) return false;
        var state = mc.world.getBlockState(pos);
        return !state.isAir() && state.getFluidState().isEmpty() && ModuleSupport.canBreak(pos);
    }

    private BlockPos nextTarget() {
        if (origin == null) return null;
        int r = radius.getValue();
        while (layer < depth.getValue()) {
            int y = origin.getY() - layer;
            while (cursorX <= r) {
                while (cursorZ <= r) {
                    int x = origin.getX() + cursorX;
                    int z = origin.getZ() + cursorZ;
                    int dz = cursorZ;
                    cursorZ++;
                    BlockPos pos = new BlockPos(x, y, z);
                    if (mineable(pos)) return pos;
                }
                cursorZ = -r;
                cursorX++;
            }
            cursorX = -r;
            layer++;
        }
        return null;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (origin == null) {
            origin = mc.player.getBlockPos();
            cursorX = -radius.getValue();
            cursorZ = -radius.getValue();
            layer = 0;
        }
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        if (target != null && !mineable(target)) target = null;
        if (target == null) target = nextTarget();
        if (target == null) return;
        if (ModuleSupport.breakBlock(target, Direction.UP, autoTool.getValue())) last = now;
    }
}
