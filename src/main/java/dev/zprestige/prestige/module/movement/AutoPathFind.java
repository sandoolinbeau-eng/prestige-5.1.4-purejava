package dev.zprestige.prestige.module.movement;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.util.math.BlockPos;

/** Auto Path Find: walks toward configured coordinates, jumping over obstacles and stopping at liquids. */
public class AutoPathFind extends Module {
    private IntSetting x;
    private IntSetting y;
    private IntSetting z;
    private FloatSetting stopDistance;
    private BoolSetting sprint;
    private BoolSetting stopAtLiquid;
    private BoolSetting jumpObstacles;

    public AutoPathFind() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        x = add(new IntSetting("X", 0, -30000000, 30000000));
        y = add(new IntSetting("Y", 64, -64, 320));
        z = add(new IntSetting("Z", 0, -30000000, 30000000));
        stopDistance = add(new FloatSetting("Stop Distance", 1.5F, 0.5F, 10.0F));
        sprint = add(new BoolSetting("Sprint", true));
        jumpObstacles = add(new BoolSetting("Jump Obstacles", true));
        stopAtLiquid = add(new BoolSetting("Stop At Liquid", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    private void release() {
        var mc = ModuleSupport.mc();
        if (mc.options == null) return;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    @Override
    public void onDisable(Object[] args) {
        release();
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.options == null) return;
        if (mc.currentScreen != null) { release(); return; }
        double dx = x.getValue() + 0.5 - mc.player.getX();
        double dz = z.getValue() + 0.5 - mc.player.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal <= stopDistance.getValue()) {
            release();
            return;
        }
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        mc.player.setYaw(yaw);
        BlockPos ahead = mc.player.getBlockPos().offset(mc.player.getHorizontalFacing());
        var aheadState = mc.world.getBlockState(ahead);
        if (stopAtLiquid.getValue() && !aheadState.getFluidState().isEmpty()) {
            release();
            ModuleSupport.actionBar("Path blocked by liquid at " + ahead.getX() + ", " + ahead.getZ());
            return;
        }
        mc.player.setSprinting(sprint.getValue() && mc.player.getHungerManager().getFoodLevel() > 6);
        mc.options.forwardKey.setPressed(true);
        if (jumpObstacles.getValue()) {
            boolean blocked = mc.player.horizontalCollision || !mc.world.getBlockState(ahead).getCollisionShape(mc.world, ahead).isEmpty();
            mc.options.jumpKey.setPressed(blocked && mc.player.isOnGround());
        }
    }
}
