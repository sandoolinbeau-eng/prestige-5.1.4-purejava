package dev.zprestige.prestige.util;

import java.util.function.Predicate;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Small, dependency-free helpers shared by the pure-Java modules added for 5.1.4 parity. */
public final class ModuleSupport {
    private ModuleSupport() {}

    public static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public static void actionBar(String message) {
        MinecraftClient c = mc();
        if (c.player != null) c.player.sendMessage(Text.literal("§d[Prestige] §f" + message), true);
    }

    public static void chat(String message) {
        MinecraftClient c = mc();
        if (c.player != null) c.player.sendMessage(Text.literal("§d[Prestige] §f" + message), false);
    }

    public static int findHotbar(Predicate<ItemStack> filter) {
        MinecraftClient c = mc();
        if (c.player == null) return -1;
        for (int i = 0; i < 9; i++) if (filter.test(c.player.getInventory().getStack(i))) return i;
        return -1;
    }

    public static int selectedSlot() {
        MinecraftClient c = mc();
        return c.player == null ? -1 : c.player.getInventory().getSelectedSlot();
    }

    public static void selectSlot(int slot) {
        MinecraftClient c = mc();
        if (c.player != null && slot >= 0 && slot < 9) c.player.getInventory().setSelectedSlot(slot);
    }

    public static boolean useMainHand() {
        MinecraftClient c = mc();
        return c.player != null && c.interactionManager != null
                && c.interactionManager.interactItem(c.player, Hand.MAIN_HAND).isAccepted();
    }

    /** Places the currently held block against a solid neighbour of {@code pos}. */
    public static boolean placeAt(BlockPos pos) {
        MinecraftClient c = mc();
        if (c.player == null || c.world == null || c.interactionManager == null) return false;
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.offset(side.getOpposite());
            BlockState state = c.world.getBlockState(neighbour);
            if (state.isAir() || state.isReplaceable()) continue;
            BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(neighbour), side, neighbour, false);
            if (c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, hit).isAccepted()) {
                c.player.swingHand(Hand.MAIN_HAND);
                return true;
            }
        }
        return false;
    }

    public static boolean canBreak(BlockPos pos) {
        MinecraftClient c = mc();
        if (c.world == null) return false;
        BlockState state = c.world.getBlockState(pos);
        return !state.isAir() && state.getHardness(c.world, pos) >= 0.0F;
    }

    /** One client tick of vanilla-style block breaking. */
    public static boolean breakBlock(BlockPos pos, Direction side, boolean selectBestTool) {
        MinecraftClient c = mc();
        if (c.player == null || c.world == null || c.interactionManager == null) return false;
        if (!canBreak(pos)) return false;
        if (selectBestTool) {
            int best = bestToolSlot(pos);
            if (best >= 0 && best != selectedSlot()) selectSlot(best);
        }
        c.interactionManager.updateBlockBreakingProgress(pos, side);
        c.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    public static int bestToolSlot(BlockPos pos) {
        MinecraftClient c = mc();
        if (c.player == null || c.world == null) return -1;
        BlockState state = c.world.getBlockState(pos);
        int best = -1;
        float bestSpeed = 1.0F;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = c.player.getInventory().getStack(i);
            float speed = stack.getMiningSpeedMultiplier(state);
            if (stack.isSuitableFor(state)) speed *= 4.0F;
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = i;
            }
        }
        return best;
    }

    public static void lookAt(Vec3d target) {
        ClientPlayerEntity p = mc().player;
        if (p == null) return;
        Vec3d eyes = p.getEyePos();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        p.setYaw(yaw);
        p.setPitch(MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    public static void sendCommand(String command) {
        MinecraftClient c = mc();
        if (c.player == null || c.player.networkHandler == null || command == null || command.isBlank()) return;
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        c.player.networkHandler.sendChatCommand(cmd);
    }

    public static void stab() {
        MinecraftClient c = mc();
        if (c.player == null || c.player.networkHandler == null) return;
        c.player.networkHandler.sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STAB, BlockPos.ORIGIN, Direction.DOWN));
    }

    public static long now() {
        return System.currentTimeMillis();
    }
}
