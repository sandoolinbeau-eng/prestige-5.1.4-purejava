package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.EnumSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;

/** Particles: client-side ambient particles around entities plus crit/damage particles on combat events. */
public class Particles extends Module {
    private EnumSetting mode;
    private FloatSetting range;
    private IntSetting density;
    private BoolSetting playersOnly;
    private BoolSetting combat;

    public Particles() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        mode = add(new EnumSetting("Mode", "Both", new String[]{"Aura", "Combat", "Both"}));
        range = add(new FloatSetting("Range", 12.0F, 2.0F, 32.0F));
        density = add(new IntSetting("Density", 2, 1, 8));
        playersOnly = add(new BoolSetting("Players Only", false));
        combat = add(new BoolSetting("Combat Particles", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.world == null || mc.player == null) return;
        boolean aura = !mode.getValue().equals("Combat");
        boolean hits = combat.getValue() && !mode.getValue().equals("Aura");
        double max = range.getValue() * range.getValue();
        int n = 0;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity living) || !living.isAlive()) continue;
            if (playersOnly.getValue() && !(e instanceof net.minecraft.entity.player.PlayerEntity)) continue;
            if (e.squaredDistanceTo(mc.player) > max) continue;
            if (aura && ((n++ + (int) mc.world.getTime()) % Math.max(1, 4 - density.getValue()) == 0)) {
                double x = living.getX() + (mc.world.random.nextDouble() - 0.5) * living.getWidth() * 1.6;
                double y = living.getBodyY(0.35 + mc.world.random.nextDouble() * 0.45);
                double z = living.getZ() + (mc.world.random.nextDouble() - 0.5) * living.getWidth() * 1.6;
                mc.world.addParticleClient(ParticleTypes.END_ROD, x, y, z, 0.0, 0.01, 0.0);
            }
            if (hits && (living.hurtTime > 0 || living.isDead())) {
                for (int i = 0; i < density.getValue(); i++) {
                    double x = living.getX() + (mc.world.random.nextDouble() - 0.5);
                    double y = living.getBodyY(mc.world.random.nextDouble());
                    double z = living.getZ() + (mc.world.random.nextDouble() - 0.5);
                    mc.world.addParticleClient(living.isDead() ? ParticleTypes.DAMAGE_INDICATOR : ParticleTypes.CRIT, x, y, z, 0.0, 0.05, 0.0);
                }
            }
        }
    }
}
