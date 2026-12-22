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
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Spawner ESP: marks spawner blocks in loaded chunks. */
public class SpawnerESP extends Module {
    private IntSetting range;
    private IntSetting interval;
    private BoolSetting notify;
    private BoolSetting trialSpawners;
    private ColorSetting color;
    private int cursor;
    private long lastScan;

    public SpawnerESP() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new IntSetting("Range", 6, 1, 16));
        interval = add(new IntSetting("Interval", 20, 5, 200));
        notify = add(new BoolSetting("Notify", true));
        trialSpawners = add(new BoolSetting("Trial Spawners", true));
        color = add(new ColorSetting("Color", new Color(255, 90, 90)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        FinderData.clear("spawner");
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
        int bottom = mc.world.getBottomY();
        int top = mc.world.getTopYInclusive() - 1;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = bottom; y <= top; y++) {
                    pos.set(c[0] * 16 + x, y, c[1] * 16 + z);
                    var state = chunk.getBlockState(pos);
                    boolean trial = trialSpawners.getValue() && (state.isOf(Blocks.TRIAL_SPAWNER) || state.isOf(Blocks.VAULT));
                    if (!state.isOf(Blocks.SPAWNER) && !trial) continue;
                    BlockPos mark = pos.toImmutable();
                    boolean isNew = !FinderData.has("spawner", mark);
                    FinderData.add("spawner", trial ? "Trial Spawner" : "Spawner", mark, color.getValue().getRGB());
                    if (isNew && notify.getValue()) ModuleSupport.actionBar((trial ? "Trial spawner" : "Spawner") + " at " + mark.getX() + ", " + mark.getY() + ", " + mark.getZ());
                }
            }
        }
    }
}
