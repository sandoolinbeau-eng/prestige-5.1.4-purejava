package dev.zprestige.prestige.world;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.util.math.BlockPos;

/**
 * Shared, renderer-agnostic marker list used by the finder, waypoint and exploration modules.
 * The pure-Java HUD overlay projects these markers to the screen; nothing here depends on a native renderer.
 */
public final class FinderData {
    private FinderData() {}

    public record Marker(String kind, String label, BlockPos pos, int color, long created) {}

    public static final List<Marker> MARKERS = new CopyOnWriteArrayList<>();
    private static final int LIMIT = 256;

    public static void add(String kind, String label, BlockPos pos, int color) {
        MARKERS.removeIf(m -> m.kind.equals(kind) && m.pos.equals(pos));
        MARKERS.add(new Marker(kind, label, pos.toImmutable(), color, System.currentTimeMillis()));
        while (MARKERS.size() > LIMIT) MARKERS.remove(0);
    }

    public static void remove(String kind, BlockPos pos) {
        MARKERS.removeIf(m -> m.kind.equals(kind) && m.pos.equals(pos));
    }

    public static void clear(String kind) {
        MARKERS.removeIf(m -> m.kind.equals(kind));
    }

    public static void clearAll() {
        MARKERS.clear();
    }

    public static boolean has(String kind, BlockPos pos) {
        for (Marker m : MARKERS) if (m.kind.equals(kind) && m.pos.equals(pos)) return true;
        return false;
    }
}
