package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * Auto Builder: builds a square platform from a hotbar block around the position where the module
 * was enabled. (A Litematica schematic loader is intentionally not bundled in the pure-Java build.)
 */
public class AutoBuilder extends Module {
    private IntSetting width;
    private IntSetting yOffset;
    private IntSetting delay;
    private BoolSetting autoSwitch;
    private BlockPos origin;
    private int cursorX, cursorZ;
    private long last;

    public AutoBuilder() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        width = add(new IntSetting("Width", 5, 1, 9));
        yOffset = add(new IntSetting("Offset Y", -1, -5, 0));
        delay = add(new IntSetting("Delay", 100, 0, 1000));
        autoSwitch = add(new BoolSetting("Auto Switch", true));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        origin = null;
        cursorX = 0;
        cursorZ = 0;
    }

    private int blockSlot() {
        var mc = ModuleSupport.mc();
        int selected = ModuleSupport.selectedSlot();
        if (mc.player.getInventory().getStack(selected).getItem() instanceof BlockItem) return selected;
        if (!autoSwitch.getValue()) return -1;
        return ModuleSupport.findHotbar(s -> s.getItem() instanceof BlockItem);
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (origin == null) origin = mc.player.getBlockPos();
        long now = ModuleSupport.now();
        if (now - last < delay.getValue()) return;
        int r = width.getValue() / 2;
        int total = (2 * r + 1) * (2 * r + 1);
        for (int attempt = 0; attempt < total; attempt++) {
            int x = origin.getX() + cursorX - r;
            int z = origin.getZ() + cursorZ - r;
            cursorZ++;
            if (cursorZ > r) {
                cursorZ = -r;
                cursorX++;
                if (cursorX > r) { cursorX = -r; cursorZ = -r; }
            }
            BlockPos pos = new BlockPos(x, origin.getY() + yOffset.getValue(), z);
            var state = mc.world.getBlockState(pos);
            if (!(state.isAir() || state.isReplaceable())) continue;
            int slot = blockSlot();
            if (slot < 0) return;
            ModuleSupport.selectSlot(slot);
            if (ModuleSupport.placeAt(pos)) {
                last = now;
                return;
            }
        }
    }
}
