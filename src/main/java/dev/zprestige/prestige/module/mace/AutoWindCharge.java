package dev.zprestige.prestige.module.mace;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;

/** Auto Wind Charge: leads every own ender pearl and fires a wind charge at it. */
public class AutoWindCharge extends Module {
    private FloatSetting range;
    private IntSetting delay;
    private BoolSetting swapBack;
    private BoolSetting onlyOnGround;
    private long last;

    public AutoWindCharge() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new FloatSetting("Range", 40.0F, 4.0F, 128.0F));
        delay = add(new IntSetting("Delay", 150, 0, 1000));
        swapBack = add(new BoolSetting("Swap Back", true));
        onlyOnGround = add(new BoolSetting("Only On Ground", false));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (onlyOnGround.getValue() && !mc.player.isOnGround()) return;
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        EnderPearlEntity pearl = null;
        double best = range.getValue() * range.getValue();
        for (var e : mc.world.getEntities()) {
            if (!(e instanceof EnderPearlEntity p) || p.getOwner() != mc.player) continue;
            double d = p.squaredDistanceTo(mc.player);
            if (d <= best) {
                best = d;
                pearl = p;
            }
        }
        if (pearl == null) return;
        int charge = ModuleSupport.findHotbar(s -> s.isOf(Items.WIND_CHARGE));
        if (charge < 0) return;
        int previous = ModuleSupport.selectedSlot();
        ModuleSupport.selectSlot(charge);
        ModuleSupport.lookAt(pearl.getEntityPos().add(pearl.getVelocity().multiply(2.0)));
        if (ModuleSupport.useMainHand()) last = now;
        if (swapBack.getValue() && previous >= 0) ModuleSupport.selectSlot(previous);
    }
}
