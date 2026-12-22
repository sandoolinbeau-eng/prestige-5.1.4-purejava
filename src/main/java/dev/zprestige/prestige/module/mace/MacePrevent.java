package dev.zprestige.prestige.module.mace;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/** Mace Prevent: raises a shield and faces an incoming mace smash attacker. */
public class MacePrevent extends Module {
    private FloatSetting range;
    private IntSetting delay;
    private BoolSetting autoSwitch;
    private BoolSetting onlyFalling;
    private long last;

    public MacePrevent() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new FloatSetting("Range", 4.5F, 2.0F, 8.0F));
        delay = add(new IntSetting("Delay", 60, 0, 500));
        autoSwitch = add(new BoolSetting("Auto Switch", true));
        onlyFalling = add(new BoolSetting("Only Falling", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    private PlayerEntity findThreat(PlayerEntity self) {
        var mc = ModuleSupport.mc();
        PlayerEntity best = null;
        double max = range.getValue() * range.getValue();
        for (PlayerEntity e : mc.world.getPlayers()) {
            if (e == self || !e.isAlive()) continue;
            if (!e.getMainHandStack().isOf(Items.MACE)) continue;
            if (onlyFalling.getValue() && e.isOnGround() && e.getVelocity().y > -0.05) continue;
            double d = e.squaredDistanceTo(self);
            if (d <= max) {
                max = d;
                best = e;
            }
        }
        return best;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.player.isUsingItem() && mc.player.getActiveHand() == Hand.OFF_HAND && mc.player.getOffHandStack().isOf(Items.SHIELD)) return;
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        PlayerEntity threat = findThreat(mc.player);
        if (threat == null) return;
        ModuleSupport.lookAt(threat.getEyePos());
        if (mc.player.getOffHandStack().isOf(Items.SHIELD)) {
            mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
            last = now;
            return;
        }
        if (!autoSwitch.getValue()) {
            if (mc.player.getMainHandStack().isOf(Items.SHIELD)) {
                ModuleSupport.useMainHand();
                last = now;
            }
            return;
        }
        int slot = ModuleSupport.findHotbar(s -> s.isOf(Items.SHIELD));
        if (slot < 0) return;
        int previous = ModuleSupport.selectedSlot();
        ModuleSupport.selectSlot(slot);
        ModuleSupport.useMainHand();
        last = now;
        if (previous >= 0) ModuleSupport.selectSlot(previous);
    }
}
