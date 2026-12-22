package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import dev.zprestige.prestige.world.FinderData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Underground Base Hunt: digs a deep 1x2 exploration tunnel at the configured Y level, periodically
 * turns, and pauses/announces when a Base Finder marker is within radar range.
 */
public class UndergroundBaseHunt extends Module {
    private IntSetting digY;
    private IntSetting delay;
    private IntSetting turnInterval;
    private IntSetting radar;
    private BoolSetting autoTool;
    private BoolSetting pauseAtBase;
    private BoolSetting notify;
    private int tick;
    private long lastDig;
    private String lastBase;

    public UndergroundBaseHunt() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        digY = add(new IntSetting("Dig Y", -59, -64, 100));
        delay = add(new IntSetting("Delay", 40, 0, 500));
        turnInterval = add(new IntSetting("Turn Interval", 8, 1, 120));
        radar = add(new IntSetting("Radar", 48, 8, 256));
        autoTool = add(new BoolSetting("Auto Tool", true));
        pauseAtBase = add(new BoolSetting("Pause At Base", true));
        notify = add(new BoolSetting("Notify", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        var mc = ModuleSupport.mc();
        if (mc.options != null) mc.options.forwardKey.setPressed(false);
        tick = 0;
        lastBase = null;
    }

    private FinderData.Marker nearbyBase() {
        var mc = ModuleSupport.mc();
        FinderData.Marker nearest = null;
        double best = (double) radar.getValue() * radar.getValue();
        for (FinderData.Marker m : FinderData.MARKERS) {
            if (!m.kind().equals("base")) continue;
            double d = m.pos().getSquaredDistance(mc.player.getEntityPos());
            if (d < best) { best = d; nearest = m; }
        }
        return nearest;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        tick++;
        FinderData.Marker base = nearbyBase();
        if (base != null) {
            String key = base.pos().toShortString();
            if (!key.equals(lastBase)) {
                lastBase = key;
                if (notify.getValue()) ModuleSupport.actionBar("Underground base detected at " + base.pos().getX() + ", " + base.pos().getY() + ", " + base.pos().getZ());
            }
            if (pauseAtBase.getValue()) {
                mc.options.forwardKey.setPressed(false);
                return;
            }
        }
        if (mc.player.getBlockY() > digY.getValue()) {
            mc.options.forwardKey.setPressed(false);
            long now = ModuleSupport.now();
            if (now - lastDig < delay.getValue()) return;
            BlockPos below = mc.player.getBlockPos().down();
            var state = mc.world.getBlockState(below);
            if (ModuleSupport.canBreak(below) && state.getFluidState().isEmpty()
                    && ModuleSupport.breakBlock(below, Direction.UP, autoTool.getValue())) lastDig = now;
            return;
        }
        mc.options.forwardKey.setPressed(true);
        if (tick % Math.max(1, turnInterval.getValue() * 20) == 0) mc.player.setYaw(mc.player.getYaw() + 90.0F);
        long now = ModuleSupport.now();
        if (now - lastDig < delay.getValue()) return;
        Direction facing = mc.player.getHorizontalFacing();
        BlockPos front = mc.player.getBlockPos().offset(facing);
        boolean broke = false;
        if (ModuleSupport.canBreak(front.up()) && ModuleSupport.breakBlock(front.up(), facing.getOpposite(), autoTool.getValue())) broke = true;
        if (ModuleSupport.canBreak(front) && ModuleSupport.breakBlock(front, facing.getOpposite(), autoTool.getValue())) broke = true;
        if (broke) lastDig = now;
    }
}
