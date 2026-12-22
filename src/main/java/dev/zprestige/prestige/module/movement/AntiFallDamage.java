package dev.zprestige.prestige.module.movement;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.EnumSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.item.Items;

/** Anti Fall Damage: uses a wind charge (aimed downwards) or a water bucket to break a lethal fall. */
public class AntiFallDamage extends Module {
    private EnumSetting mode;
    private FloatSetting minFall;
    private IntSetting delay;
    private BoolSetting autoSwitch;
    private long last;

    public AntiFallDamage() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        mode = add(new EnumSetting("Mode", "Wind Charge", new String[]{"Wind Charge", "Water Bucket"}));
        minFall = add(new FloatSetting("Min Fall", 3.0F, 1.0F, 12.0F));
        delay = add(new IntSetting("Delay", 300, 0, 1500));
        autoSwitch = add(new BoolSetting("Auto Switch", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.player.isOnGround() || mc.player.isGliding() || mc.player.isTouchingWater() || mc.player.isSubmergedInWater()) return;
        if (mc.player.fallDistance < minFall.getValue() || mc.player.getVelocity().y > -0.25) return;
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        int previous = ModuleSupport.selectedSlot();
        if (mode.getValue().equals("Water Bucket")) {
            int slot = ModuleSupport.findHotbar(s -> s.isOf(Items.WATER_BUCKET));
            if (slot < 0) return;
            ModuleSupport.selectSlot(slot);
            mc.player.setPitch(90.0F);
            var pos = mc.player.getBlockPos();
            if (ModuleSupport.placeAt(pos)) last = now;
        } else {
            int slot = ModuleSupport.findHotbar(s -> s.isOf(Items.WIND_CHARGE));
            if (slot < 0) return;
            if (!autoSwitch.getValue() && previous != slot) return;
            ModuleSupport.selectSlot(slot);
            mc.player.setPitch(90.0F);
            if (ModuleSupport.useMainHand()) last = now;
        }
        if (autoSwitch.getValue() && previous >= 0) ModuleSupport.selectSlot(previous);
    }
}
