package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;

/** Auto Elytra Fly: deploys an equipped elytra, boosts with fireworks on a delay and slowly sweeps the heading. */
public class AutoElytraFly extends Module {
    private IntSetting boostDelay;
    private IntSetting minY;
    private IntSetting turnInterval;
    private BoolSetting sweep;
    private BoolSetting autoSwap;
    private int tick;
    private long lastBoost;

    public AutoElytraFly() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        boostDelay = add(new IntSetting("Boost Delay", 25, 5, 120));
        minY = add(new IntSetting("Min Y", 70, -64, 320));
        turnInterval = add(new IntSetting("Turn Interval", 6, 1, 60));
        sweep = add(new BoolSetting("Sweep", true));
        autoSwap = add(new BoolSetting("Auto Swap", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        tick = 0;
    }

    private int findElytra() {
        var mc = ModuleSupport.mc();
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i).isOf(Items.ELYTRA)) return i;
        return -1;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.options == null) return;
        tick++;
        if (autoSwap.getValue() && !mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA) && mc.player.isOnGround()) {
            int slot = findElytra();
            if (slot >= 0) {
                int previous = ModuleSupport.selectedSlot();
                ModuleSupport.selectSlot(slot);
                ModuleSupport.useMainHand();
                if (previous >= 0) ModuleSupport.selectSlot(previous);
                return;
            }
        }
        if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) return;
        if (mc.player.isOnGround()) {
            mc.options.jumpKey.setPressed(true);
            return;
        }
        mc.options.jumpKey.setPressed(false);
        if (!mc.player.isGliding() && mc.player.getVelocity().y < 0.0) {
            ModuleSupport.useMainHand();
            return;
        }
        if (sweep.getValue() && tick % Math.max(1, turnInterval.getValue() * 20) == 0) {
            mc.player.setYaw(mc.player.getYaw() + 10.0F);
        }
        if (mc.player.getBlockY() < minY.getValue() && !mc.player.isGliding()) return;
        long now = ModuleSupport.now();
        if (now - lastBoost < boostDelay.getValue() * 50L) return;
        int slot = ModuleSupport.findHotbar(s -> s.isOf(Items.FIREWORK_ROCKET));
        if (slot < 0) return;
        int previous = ModuleSupport.selectedSlot();
        ModuleSupport.selectSlot(slot);
        if (ModuleSupport.useMainHand()) lastBoost = now;
        if (previous >= 0) ModuleSupport.selectSlot(previous);
    }
}
