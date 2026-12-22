package dev.zprestige.prestige.module.combat;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;

/** Auto Stun Web: on an attack swing, webs the target's landing block, optionally hits the target and swaps back. */
public class AutoStunWeb extends Module {
    private FloatSetting range;
    private IntSetting delay;
    private BoolSetting swapBack;
    private BoolSetting attackTarget;
    private BoolSetting onlyOnGround;
    private long last;

    public AutoStunWeb() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new FloatSetting("Range", 4.5F, 1.0F, 6.0F));
        delay = add(new IntSetting("Delay", 180, 0, 1000));
        swapBack = add(new BoolSetting("Swap Back", true));
        attackTarget = add(new BoolSetting("Attack", true));
        onlyOnGround = add(new BoolSetting("Only On Ground", false));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.options == null || mc.interactionManager == null) return;
        if (!mc.options.attackKey.isPressed()) return;
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        LivingEntity target = findTarget(mc.player);
        if (target == null) return;
        if (onlyOnGround.getValue() && !target.isOnGround()) return;
        int webSlot = ModuleSupport.findHotbar(s -> s.isOf(Items.COBWEB));
        if (webSlot < 0) return;
        BlockPos pos = target.getBlockPos();
        var state = mc.world.getBlockState(pos);
        if (!(state.isAir() || state.isReplaceable())) return;
        int previous = ModuleSupport.selectedSlot();
        ModuleSupport.selectSlot(webSlot);
        boolean placed = ModuleSupport.placeAt(pos);
        if (placed) {
            last = now;
            if (attackTarget.getValue() && target.isAlive()) {
                mc.interactionManager.attackEntity(mc.player, target);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
        if (swapBack.getValue() && previous >= 0) ModuleSupport.selectSlot(previous);
    }

    private LivingEntity findTarget(PlayerEntity self) {
        var mc = ModuleSupport.mc();
        if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living && living != self) return living;
        LivingEntity best = null;
        double max = range.getValue() * range.getValue();
        for (var e : mc.world.getPlayers()) {
            if (e == self || !e.isAlive()) continue;
            double d = e.squaredDistanceTo(self);
            if (d <= max) {
                max = d;
                best = e;
            }
        }
        return best;
    }
}
