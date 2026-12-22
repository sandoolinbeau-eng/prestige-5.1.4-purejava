package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.EnumSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import dev.zprestige.prestige.world.FinderData;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Auto Base Hunt: "Elytra" mode boosts gliding with fireworks and slowly sweeps the horizon;
 * "Dig" mode digs a 1x2 tunnel at the configured Y level and walks through it. Nearby markers
 * produced by Base Finder are announced in the action bar.
 */
public class AutoBaseHunt extends Module {
    private EnumSetting mode;
    private IntSetting fireworkDelay;
    private IntSetting turnInterval;
    private IntSetting digY;
    private IntSetting digDelay;
    private BoolSetting autoTool;
    private BoolSetting announceBases;
    private int tick;
    private long lastDig;
    private long lastFirework;
    private String lastBase;

    public AutoBaseHunt() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        mode = add(new EnumSetting("Mode", "Elytra", new String[]{"Elytra", "Dig"}));
        fireworkDelay = add(new IntSetting("Firework Delay", 25, 5, 100));
        turnInterval = add(new IntSetting("Turn Interval", 5, 1, 60));
        digY = add(new IntSetting("Dig Y", -59, -64, 100));
        digDelay = add(new IntSetting("Dig Delay", 40, 0, 500));
        autoTool = add(new BoolSetting("Auto Tool", true));
        announceBases = add(new BoolSetting("Announce Bases", true));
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

    private void announce() {
        if (!announceBases.getValue()) return;
        var mc = ModuleSupport.mc();
        if (mc.player == null) return;
        FinderData.Marker nearest = null;
        double best = 96.0 * 96.0;
        for (FinderData.Marker m : FinderData.MARKERS) {
            if (!m.kind().equals("base")) continue;
            double d = m.pos().getSquaredDistance(mc.player.getEntityPos());
            if (d < best) { best = d; nearest = m; }
        }
        if (nearest == null) return;
        String key = nearest.pos().toShortString();
        if (!key.equals(lastBase)) {
            lastBase = key;
            ModuleSupport.actionBar("Base spotted at " + nearest.pos().getX() + ", " + nearest.pos().getY() + ", " + nearest.pos().getZ());
        }
    }

    private void elytra() {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        if (tick % Math.max(1, turnInterval.getValue() * 20) == 0) mc.player.setYaw(mc.player.getYaw() + 12.0F);
        long now = ModuleSupport.now();
        if (now - lastFirework < fireworkDelay.getValue() * 50L) return;
        boolean hasElytra = mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        if (!hasElytra) return;
        if (!mc.player.isGliding()) {
            if (mc.player.isOnGround()) mc.player.setVelocity(mc.player.getVelocity().x, 0.42, mc.player.getVelocity().z);
            return;
        }
        int slot = ModuleSupport.findHotbar(s -> s.isOf(Items.FIREWORK_ROCKET));
        if (slot < 0) return;
        int previous = ModuleSupport.selectedSlot();
        ModuleSupport.selectSlot(slot);
        if (ModuleSupport.useMainHand()) lastFirework = now;
        if (previous >= 0) ModuleSupport.selectSlot(previous);
    }

    private void dig() {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.player.getBlockY() > digY.getValue()) {
            long now = ModuleSupport.now();
            if (now - lastDig >= digDelay.getValue()) {
                BlockPos below = mc.player.getBlockPos().down();
                var state = mc.world.getBlockState(below);
                if (ModuleSupport.canBreak(below) && state.getFluidState().isEmpty()
                        && ModuleSupport.breakBlock(below, Direction.UP, autoTool.getValue())) lastDig = now;
            }
            return;
        }
        mc.options.forwardKey.setPressed(true);
        long now = ModuleSupport.now();
        if (now - lastDig < digDelay.getValue()) return;
        Direction facing = mc.player.getHorizontalFacing();
        BlockPos front = mc.player.getBlockPos().offset(facing);
        BlockPos head = front.up();
        boolean broke = false;
        if (ModuleSupport.canBreak(head) && ModuleSupport.breakBlock(head, facing.getOpposite(), autoTool.getValue())) broke = true;
        if (ModuleSupport.canBreak(front) && ModuleSupport.breakBlock(front, facing.getOpposite(), autoTool.getValue())) broke = true;
        if (broke) lastDig = now;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        tick++;
        announce();
        if (mode.getValue().equals("Dig")) dig(); else elytra();
    }
}
