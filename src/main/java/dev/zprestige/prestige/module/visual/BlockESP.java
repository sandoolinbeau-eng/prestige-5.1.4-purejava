package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.ColorSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.TextSetting;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import dev.zprestige.prestige.world.FinderData;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Block ESP: marks configured blocks found in loaded chunks. */
public class BlockESP extends Module {
    private TextSetting blocks;
    private IntSetting range;
    private IntSetting interval;
    private BoolSetting notify;
    private ColorSetting color;
    private int cursor;
    private long lastScan;
    private String cachedSpec;
    private Set<Block> cachedBlocks = Set.of();

    public BlockESP() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        blocks = add(new TextSetting("Blocks", "diamond_ore,deepslate_diamond_ore,ancient_debris,spawner", "diamond_ore,ancient_debris"));
        range = add(new IntSetting("Range", 5, 1, 12));
        interval = add(new IntSetting("Interval", 15, 5, 200));
        notify = add(new BoolSetting("Notify", true));
        color = add(new ColorSetting("Color", new Color(90, 255, 170)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        FinderData.clear("blockesp");
        cursor = 0;
        lastScan = 0;
    }

    private Set<Block> targets() {
        String spec = blocks.getValue();
        if (spec.equals(cachedSpec)) return cachedBlocks;
        cachedSpec = spec;
        Set<Block> out = new HashSet<>();
        for (String raw : spec.split(",")) {
            String id = raw.trim().toLowerCase();
            if (id.isEmpty()) continue;
            if (!id.contains(":")) id = "minecraft:" + id;
            Identifier identifier = Identifier.tryParse(id);
            if (identifier == null) continue;
            Registries.BLOCK.getOptionalValue(identifier).ifPresent(out::add);
        }
        cachedBlocks = out;
        return out;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        long now = ModuleSupport.now();
        if (now - lastScan < interval.getValue() * 50L) return;
        lastScan = now;
        Set<Block> wanted = targets();
        if (wanted.isEmpty()) return;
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
        int found = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = bottom; y <= top; y++) {
                    pos.set(c[0] * 16 + x, y, c[1] * 16 + z);
                    var state = chunk.getBlockState(pos);
                    if (state.isAir() || !wanted.contains(state.getBlock())) continue;
                    BlockPos mark = pos.toImmutable();
                    String label = Registries.BLOCK.getId(state.getBlock()).getPath();
                    boolean isNew = !FinderData.has("blockesp", mark);
                    FinderData.add("blockesp", label, mark, color.getValue().getRGB());
                    if (isNew && notify.getValue() && found++ < 3) ModuleSupport.actionBar(label + " at " + mark.getX() + ", " + mark.getY() + ", " + mark.getZ());
                }
            }
        }
    }
}
