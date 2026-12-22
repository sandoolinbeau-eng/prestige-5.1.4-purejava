package dev.zprestige.prestige.module.spear;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** Spear Silent Aim: while charging/using a spear, silently snaps aim onto the best target just before release. */
public class SpearSilentAim extends Module {
    private FloatSetting range;
    private FloatSetting fov;
    private BoolSetting playersOnly;
    private BoolSetting autoLunge;

    public SpearSilentAim() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new FloatSetting("Range", 5.0F, 1.0F, 12.0F));
        fov = add(new FloatSetting("Fov", 140.0F, 10.0F, 360.0F));
        playersOnly = add(new BoolSetting("Players Only", true));
        autoLunge = add(new BoolSetting("Auto Lunge", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (!mc.player.getMainHandStack().isIn(ItemTags.SPEARS)) return;
        boolean using = mc.player.isUsingItem() || mc.options.useKey.isPressed();
        if (!using) return;
        LivingEntity target = findTarget(mc.player);
        if (target == null) return;
        Vec3d aim = target.getEyePos().add(0.0, -0.35, 0.0);
        ModuleSupport.lookAt(aim);
        if (autoLunge.getValue() && mc.player.getAttackCooldownProgress(0.0F) >= 1.0F) {
            var component = mc.player.getMainHandStack().get(net.minecraft.component.DataComponentTypes.PIERCING_WEAPON);
            if (component != null) {
                mc.interactionManager.attackWithPiercingWeapon(component);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    private LivingEntity findTarget(PlayerEntity self) {
        var mc = ModuleSupport.mc();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        double maxRange = range.getValue();
        double maxAngle = Math.cos(Math.toRadians(fov.getValue() / 2.0));
        Vec3d look = self.getRotationVec(1.0F).normalize();
        for (var e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity living) || living == self || !living.isAlive()) continue;
            if (playersOnly.getValue() && !(e instanceof PlayerEntity)) continue;
            double dist = living.distanceTo(self);
            if (dist > maxRange) continue;
            Vec3d dir = living.getEyePos().subtract(self.getEyePos()).normalize();
            double dot = dir.dotProduct(look);
            if (fov.getValue() < 359.0F && dot < maxAngle) continue;
            double score = dist * (1.5 - dot * 0.5);
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }
}
