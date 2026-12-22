package dev.zprestige.prestige.hud;

import dev.zprestige.prestige.module.visual.RegionMap;
import dev.zprestige.prestige.module.visual.Waypoints;
import dev.zprestige.prestige.world.FinderData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Pure-Java HUD overlay rendered through Fabric's HudRenderCallback. Draws world markers
 * produced by the finder / ESP / waypoint modules plus the Region Map minimap. Uses only
 * DrawContext quads and the vanilla text renderer; no native libraries or ImGui.
 */
public final class PureHudOverlay {
    private PureHudOverlay() {}

    private static final int MAX_LABEL_DISTANCE = 2000;

    public static void onHud(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.world == null || mc.gameRenderer == null) return;
        try {
            renderMarkers(ctx, mc);
            renderRegionMap(ctx, mc);
        } catch (Throwable ignored) {
        }
    }

    private static Vector3f project(MinecraftClient mc, Vec3d pos, Matrix4f proj, Matrix4f view) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        Vector4f v = new Vector4f((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z), 1.0F);
        view.transform(v);
        if (v.z >= 0.0F) return null;
        Vector4f clip = new Vector4f(v);
        proj.transform(clip);
        if (clip.w <= 0.0001F) return null;
        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        if (ndcX < -3.0F || ndcX > 3.0F || ndcY < -3.0F || ndcY > 3.0F) return null;
        float width = mc.getWindow().getScaledWidth();
        float height = mc.getWindow().getScaledHeight();
        float sx = (ndcX * 0.5F + 0.5F) * width;
        float sy = (0.5F - ndcY * 0.5F) * height;
        return new Vector3f(sx, sy, clip.z / clip.w);
    }

    private static void renderMarkers(DrawContext ctx, MinecraftClient mc) {
        if (FinderData.MARKERS.isEmpty()) return;
        var gameRenderer = mc.gameRenderer;
        if (gameRenderer == null) return;
        Camera camera = gameRenderer.getCamera();
        float fov = mc.options.getFov().getValue().floatValue();
        Matrix4f proj = gameRenderer.getBasicProjectionMatrix(fov);
        Matrix4f view = new Matrix4f().rotation(camera.getRotation().conjugate(new Quaternionf()));
        int width = mc.getWindow().getScaledWidth();
        int height = mc.getWindow().getScaledHeight();
        int cx = width / 2;
        int cy = height / 2;
        long now = System.currentTimeMillis();
        for (FinderData.Marker marker : FinderData.MARKERS) {
            Vec3d center = Vec3d.ofCenter(marker.pos()).add(0.0, 0.5, 0.0);
            double dist = mc.player.getEyePos().distanceTo(center);
            int argb = marker.color() | 0xFF000000;
            Vector3f screen = project(mc, center, proj, view);
            boolean waypoint = marker.kind().equals("waypoint");
            if (screen == null) {
                if (waypoint && Waypoints.SHOW_TRACERS && Waypoints.ENABLED) {
                    // Marker behind the camera or off-screen: draw a tracer to the nearest screen edge.
                    Vec3d to = center.subtract(mc.player.getEntityPos());
                    double yaw = Math.atan2(to.z, to.x);
                    int ex = cx + (int) (Math.cos(yaw) * (width / 2 - 12));
                    int ey = cy - (int) (Math.sin(yaw) * (height / 2 - 12));
                    ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, argb);
                    drawLine(ctx, cx, cy, ex, ey, argb);
                }
                continue;
            }
            int sx = Math.round(screen.x);
            int sy = Math.round(screen.y);
            if (waypoint && Waypoints.SHOW_TRACERS) drawLine(ctx, cx, cy, sx, sy, argb);
            if (waypoint && Waypoints.SHOW_BEAMS) {
                int top = Math.max(4, sy - 80);
                for (int y = top; y < sy; y += 3) ctx.fill(sx, y, sx + 2, y + 2, argb);
            }
            ctx.fill(sx - 4, sy - 4, sx + 4, sy + 4, argb);
            ctx.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFF000000);
            boolean showLabel = waypoint ? Waypoints.SHOW_LABELS : dist < 96.0 || now % 4000 < 2500;
            if (showLabel) {
                String label = marker.label();
                if ((waypoint && Waypoints.SHOW_DISTANCE) || !waypoint) label = label + " " + Math.round(dist) + "m";
                ctx.drawTextWithShadow(mc.textRenderer, label, sx + 7, sy - 4, argb);
            }
        }
    }

    private static void renderRegionMap(DrawContext ctx, MinecraftClient mc) {
        if (!RegionMap.ACTIVE) return;
        int size = Math.max(50, Math.min(160, RegionMap.SIZE));
        int margin = 8;
        int x1 = mc.getWindow().getScaledWidth() - size - margin;
        int y1 = margin;
        int x2 = x1 + size;
        int y2 = y1 + size;
        ctx.fill(x1 - 2, y1 - 2, x2 + 2, y2 + 2, 0xE0100E18);
        ctx.fill(x1, y1, x2, y2, 0xB0201B33);
        int accent = RegionMap.COLOR | 0xFF000000;
        if (RegionMap.GRID) {
            int step = size / 4;
            for (int i = 1; i < 4; i++) {
                ctx.fill(x1 + i * step, y1, x1 + i * step + 1, y2, 0x40FFFFFF);
                ctx.fill(x1, y1 + i * step, x2, y1 + i * step + 1, 0x40FFFFFF);
            }
        }
        float scale = Math.max(0.25F, RegionMap.SCALE);
        double pxPerBlock = (size / 2.0) / (size * 0.5 * scale / 8.0); // keeps the map readable at any size
        pxPerBlock = Math.max(0.35, Math.min(2.5, pxPerBlock));
        int mx = (x1 + x2) / 2;
        int my = (y1 + y2) / 2;
        if (RegionMap.PLAYERS) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player) continue;
                double dx = player.getX() - mc.player.getX();
                double dz = player.getZ() - mc.player.getZ();
                int sx = mx + (int) (dx * pxPerBlock);
                int sy = my + (int) (dz * pxPerBlock);
                if (sx < x1 + 2 || sx > x2 - 2 || sy < y1 + 2 || sy > y2 - 2) continue;
                ctx.fill(sx - 2, sy - 2, sx + 3, sy + 3, 0xFFFF5A5A);
            }
        }
        if (RegionMap.WAYPOINTS && Waypoints.ENABLED) {
            for (Waypoints.Point pt : Waypoints.POINTS) {
                double dx = pt.pos().getX() - mc.player.getX();
                double dz = pt.pos().getZ() - mc.player.getZ();
                int sx = mx + (int) (dx * pxPerBlock);
                int sy = my + (int) (dz * pxPerBlock);
                if (sx < x1 + 2 || sx > x2 - 2 || sy < y1 + 2 || sy > y2 - 2) continue;
                ctx.fill(sx - 2, sy - 2, sx + 3, sy + 3, Waypoints.COLOR);
            }
        }
        // Player arrow / dot at centre
        ctx.fill(mx - 3, my - 3, mx + 4, my + 4, accent);
        ctx.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFFFFFFFF);
        BlockPos pos = mc.player.getBlockPos();
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        int regionX = pos.getX() >> 9, regionZ = pos.getZ() >> 9;
        ctx.drawTextWithShadow(mc.textRenderer, "Region " + regionX + ", " + regionZ, x1 + 4, y1 + 4, 0xFFFFFFFF);
        ctx.drawTextWithShadow(mc.textRenderer, "Chunk " + chunkX + ", " + chunkZ, x1 + 4, y1 + 14, 0xFFD8D4F5);
        ctx.drawTextWithShadow(mc.textRenderer, pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), x1 + 4, y2 - 12, ~accent);
    }

    /** Bresenham line with 1px rectangles. */
    private static void drawLine(DrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        int dx = Math.abs(x2 - x1), dy = Math.abs(y2 - y1);
        int sx = x1 < x2 ? 1 : -1, sy = y1 < y2 ? 1 : -1;
        int err = dx - dy;
        int steps = 0;
        while (steps++ < 1200) {
            ctx.fill(x1, y1, x1 + 1, y1 + 1, color);
            if (x1 == x2 && y1 == y2) break;
            int e2 = err * 2;
            if (e2 > -dy) { err -= dy; x1 += sx; }
            if (e2 < dx) { err += dx; y1 += sy; }
        }
    }
}
