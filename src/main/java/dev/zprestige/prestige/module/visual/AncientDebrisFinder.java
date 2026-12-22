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
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Ancient Debris Finder: scans loaded Nether chunks and marks chunks containing clusters of ancient debris. */
public class AncientDebrisFinder extends Module {
    private IntSetting range;
    private IntSetting minCount;
    private IntSetting interval;
    private BoolSetting notify;
    private BoolSetting onlyNether;
    private ColorSetting color;
    private int cursor;
    private long lastScan;

    public AncientDebrisFinder() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new IntSetting("Range", 3, 1, 8));
        minCount = add(new IntSetting("Min Count", 2, 1, 20));
        interval = add(new IntSetting("Interval", 20, 5, 200));
        notify = add(new BoolSetting("Notify", true));
        onlyNether = add(new BoolSetting("Only Nether", true));
        color = add(new ColorSetting("Color", new Color(160, 90, 255)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        FinderData.clear("debris");
        cursor = 0;
        lastScan = 0;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        if (onlyNether.getValue() && mc.world.getRegistryKey() != World.NETHER) return;
        long now = ModuleSupport.now();
        if (now - lastScan < interval.getValue() * 50L) return;
        lastScan = now;
        int r = range.getValue();
        List<int[]> chunks = new ArrayList<>();
        ChunkPos center = mc.player.getChunkPos();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) chunks.add(new int[]{center.x + dx, center.z + dz});
        if (chunks.isEmpty()) return;
        int[] c = chunks.get(cursor++ % chunks.size());
        WorldChunk chunk = mc.world.getChunkManager().getChunk(c[0], c[1], ChunkStatus.FULL, false);
        if (chunk == null) return;
        int bottom = mc.world.getBottomY();
        int top = Math.min(mc.world.getTopYInclusive(), 160);
        int count = 0;
        BlockPos first = null;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = bottom; y <= top; y++) {
                    pos.set(c[0] * 16 + x, y, c[1] * 16 + z);
                    if (chunk.getBlockState(pos).isOf(Blocks.ANCIENT_DEBRIS)) {
                        count++;
                        if (first == null) first = pos.toImmutable();
                    }
                }
            }
        }
        if (count >= minCount.getValue() && first != null) {
            boolean isNew = !FinderData.has("debris", first);
            FinderData.add("debris", "Ancient Debris x" + count, first, color.getValue().getRGB());
            if (isNew && notify.getValue()) ModuleSupport.actionBar("Ancient debris x" + count + " at " + first.getX() + ", " + first.getY() + ", " + first.getZ());
        }
    }
}
