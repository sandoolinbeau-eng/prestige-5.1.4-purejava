package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.ColorSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import dev.zprestige.prestige.world.FinderData;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Tunnel ESP: finds straight vertical air shafts (mineshafts, dug shafts) in loaded chunks. */
public class TunnelESP extends Module {
    private IntSetting range;
    private IntSetting minHeight;
    private IntSetting maxY;
    private IntSetting interval;
    private BoolSetting notify;
    private ColorSetting color;
    private int cursor;
    private long lastScan;

    public TunnelESP() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new IntSetting("Range", 4, 1, 12));
        minHeight = add(new IntSetting("Min Height", 12, 4, 64));
        maxY = add(new IntSetting("Max Y", 60, -64, 320));
        interval = add(new IntSetting("Interval", 20, 5, 200));
        notify = add(new BoolSetting("Notify", true));
        color = add(new ColorSetting("Color", new Color(120, 220, 255)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        FinderData.clear("tunnel");
        cursor = 0;
        lastScan = 0;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        long now = ModuleSupport.now();
        if (now - lastScan < interval.getValue() * 50L) return;
        lastScan = now;
        int r = range.getValue();
        ChunkPos center = mc.player.getChunkPos();
        List<int[]> chunks = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) chunks.add(new int[]{center.x + dx, center.z + dz});
        int[] c = chunks.get(cursor++ % chunks.size());
        WorldChunk chunk = mc.world.getChunkManager().getChunk(c[0], c[1], ChunkStatus.FULL, false);
        if (chunk == null) return;
        int bottom = Math.max(mc.world.getBottomY(), mc.player.getBlockY() - 4);
        int top = Math.min(mc.world.getTopYInclusive() - 1, maxY.getValue());
        int need = minHeight.getValue();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int run = 0;
                int startY = -1;
                for (int y = bottom; y <= top; y++) {
                    pos.set(c[0] * 16 + x, y, c[1] * 16 + z);
                    if (chunk.getBlockState(pos).isAir()) {
                        if (run == 0) startY = y;
                        run++;
                        if (run >= need) {
                            BlockPos mark = new BlockPos(c[0] * 16 + x, startY + run / 2, c[1] * 16 + z);
                            boolean isNew = !FinderData.has("tunnel", mark);
                            FinderData.add("tunnel", "Shaft y" + startY + "-" + (startY + run), mark, color.getValue().getRGB());
                            if (isNew && notify.getValue()) ModuleSupport.actionBar("Tunnel at " + mark.getX() + ", " + mark.getY() + ", " + mark.getZ());
                            break;
                        }
                    } else {
                        run = 0;
                    }
                }
            }
        }
    }
}
