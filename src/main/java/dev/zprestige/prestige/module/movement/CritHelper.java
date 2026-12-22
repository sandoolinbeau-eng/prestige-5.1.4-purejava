package dev.zprestige.prestige.module.movement;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.EnumSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.RangeSetting;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Crit Helper: jumps (or bumps the client-side vertical velocity) right before an attack so the
 * vanilla critical-hit condition (falling, not on ground, not climbing/water) is met.
 */
public class CritHelper extends Module {
    private EnumSetting mode;
    private RangeSetting delay;
    private IntSetting cooldown;
    private BoolSetting onlyOnGround;
    private BoolSetting requireTarget;
    private long last;

    public CritHelper() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        mode = add(new EnumSetting("Mode", "Jump", new String[]{"Jump", "Low Jump"}));
        delay = add(new RangeSetting("Delay", 80.0F, 140.0F, 0.0F, 500.0F));
        cooldown = add(new IntSetting("Cooldown", 220, 0, 1000));
        onlyOnGround = add(new BoolSetting("Only On Ground", true));
        requireTarget = add(new BoolSetting("Require Target", false));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.options == null) return;
        if (!mc.options.attackKey.isPressed()) return;
        long now = ModuleSupport.now();
        if (now - last < cooldown.getValue()) return;
        if (onlyOnGround.getValue() && !mc.player.isOnGround()) return;
        if (mc.player.isTouchingWater() || mc.player.isClimbing() || mc.player.isGliding()) return;
        if (mc.player.getAttackCooldownProgress(0.0F) < 0.85F) return;
        if (requireTarget.getValue() && findTarget(mc.player) == null) return;
        double vy = mode.getValue().equals("Low Jump") ? 0.33D : 0.42D;
        mc.player.setVelocity(mc.player.getVelocity().x, vy, mc.player.getVelocity().z);
        mc.player.setSprinting(false);
        last = now;
    }

    private Entity findTarget(PlayerEntity self) {
        var mc = ModuleSupport.mc();
        if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living && living != self) return living;
        Entity best = null;
        double bestDist = 3.6 * 3.6;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity) || e == self || !e.isAlive()) continue;
            double d = e.squaredDistanceTo(self);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }
}
