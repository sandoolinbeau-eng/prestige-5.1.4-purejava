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
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Base ESP: marks chunks below the surface that contain storage and redstone clusters. */
public class BaseESP extends Module {
    private IntSetting range;
    private IntSetting maxY;
    private IntSetting minScore;
    private IntSetting interval;
    private BoolSetting notify;
    private ColorSetting color;
    private int cursor;
    private long lastScan;

    public BaseESP() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new IntSetting("Range", 5, 1, 12));
        maxY = add(new IntSetting("Max Y", 0, -64, 64));
        minScore = add(new IntSetting("Min Score", 5, 1, 50));
        interval = add(new IntSetting("Interval", 15, 5, 200));
        notify = add(new BoolSetting("Notify", true));
        color = add(new ColorSetting("Color", new Color(255, 80, 160)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        FinderData.clear("baseesp");
        cursor = 0;
        lastScan = 0;
    }

    private int score(String path) {
        if (path.contains("chest") || path.contains("barrel") || path.contains("shulker_box")) return 3;
        if (path.contains("hopper") || path.contains("dispenser") || path.contains("dropper")
                || path.contains("furnace") || path.contains("anvil") || path.contains("brewing_stand")) return 2;
        if (path.equals("redstone_block") || path.equals("redstone_torch") || path.equals("redstone_wall_torch")
                || path.equals("repeater") || path.equals("comparator") || path.equals("observer")
                || path.equals("piston") || path.equals("sticky_piston") || path.equals("lectern")
                || path.equals("trapped_chest") || path.equals("jukebox") || path.equals("note_block")) return 2;
        return 0;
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
        int bottom = Math.max(mc.world.getBottomY(), mc.player.getBlockY() - 96);
        int top = Math.min(mc.world.getTopYInclusive() - 1, maxY.getValue());
        int score = 0;
        BlockPos best = null;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = bottom; y <= top; y++) {
                    pos.set(c[0] * 16 + x, y, c[1] * 16 + z);
                    var state = chunk.getBlockState(pos);
                    if (state.isAir()) continue;
                    int s = score(Registries.BLOCK.getId(state.getBlock()).getPath());
                    if (s > 0) {
                        score += s;
                        if (best == null) best = pos.toImmutable();
                    }
                }
            }
        }
        if (score >= minScore.getValue() && best != null) {
            BlockPos mark = new BlockPos(c[0] * 16 + 8, best.getY(), c[1] * 16 + 8);
            boolean isNew = !FinderData.has("baseesp", mark);
            FinderData.add("baseesp", "Base ESP (" + score + ")", mark, color.getValue().getRGB());
            if (isNew && notify.getValue()) ModuleSupport.actionBar("Base ESP (" + score + ") in chunk " + c[0] + ", " + c[1]);
        }
    }
}
