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

/**
 * Base Finder: scores every loaded chunk by the number of player-placed utility blocks (storage,
 * furnaces, crafting stations, light sources, redstone, beds) and marks suspicious chunks.
 */
public class BaseFinder extends Module {
    private IntSetting range;
    private IntSetting minScore;
    private IntSetting yRange;
    private IntSetting interval;
    private BoolSetting notify;
    private ColorSetting color;
    private int cursor;
    private long lastScan;

    public BaseFinder() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        range = add(new IntSetting("Range", 4, 1, 12));
        minScore = add(new IntSetting("Min Score", 8, 1, 100));
        yRange = add(new IntSetting("Y Range", 32, 8, 128));
        interval = add(new IntSetting("Interval", 15, 5, 200));
        notify = add(new BoolSetting("Notify", true));
        color = add(new ColorSetting("Color", new Color(255, 170, 60)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        FinderData.clear("base");
        cursor = 0;
        lastScan = 0;
    }

    private int score(String path) {
        if (path.contains("chest") || path.contains("barrel") || path.contains("shulker_box")) return 3;
        if (path.contains("furnace") || path.contains("smoker") || path.contains("blast_furnace")
                || path.equals("hopper") || path.equals("dispenser") || path.equals("dropper")
                || path.equals("brewing_stand") || path.equals("enchanting_table")
                || path.equals("anvil") || path.contains("_anvil") || path.equals("grindstone")
                || path.equals("stonecutter") || path.equals("smithing_table")
                || path.equals("cartography_table") || path.equals("fletching_table")
                || path.equals("loom") || path.equals("composter") || path.equals("cauldron")
                || path.equals("beacon") || path.equals("conduit") || path.equals("respawn_anchor")
                || path.equals("ender_chest") || path.equals("jukebox") || path.equals("note_block")
                || path.equals("bookshelf") || path.equals("chiseled_bookshelf")) return 2;
        if (path.equals("crafting_table") || path.equals("torch") || path.equals("wall_torch")
                || path.equals("soul_torch") || path.equals("soul_wall_torch") || path.equals("lantern")
                || path.equals("soul_lantern") || path.equals("sea_lantern") || path.equals("glowstone")
                || path.equals("ladder") || path.equals("scaffolding") || path.equals("redstone_block")
                || path.equals("piston") || path.equals("sticky_piston") || path.equals("observer")
                || path.endsWith("_bed") || path.endsWith("_sign") || path.endsWith("_door")
                || path.contains("_trapdoor") || path.equals("iron_block") || path.equals("gold_block")
                || path.equals("diamond_block") || path.equals("netherite_block") || path.equals("emerald_block")) return 1;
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
        int bottom = Math.max(mc.world.getBottomY(), mc.player.getBlockY() - yRange.getValue());
        int top = Math.min(mc.world.getTopYInclusive() - 1, mc.player.getBlockY() + yRange.getValue());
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
            BlockPos marker = new BlockPos(c[0] * 16 + 8, best.getY(), c[1] * 16 + 8);
            boolean isNew = !FinderData.has("base", marker);
            FinderData.add("base", "Base score " + score, marker, color.getValue().getRGB());
            if (isNew && notify.getValue()) ModuleSupport.actionBar("Possible base (" + score + ") in chunk " + c[0] + ", " + c[1]);
        }
    }
}
