package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.KeybindSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.TextSetting;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import dev.zprestige.prestige.world.FinderData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

/** Waypoints: persistent named positions with HUD beams, labels, distances and tracers. */
public class Waypoints extends Module {
    public record Point(String name, BlockPos pos) {}

    private KeybindSetting addKey;
    private KeybindSetting clearKey;
    private TextSetting prefix;
    private BoolSetting labels;
    private BoolSetting tracers;
    private BoolSetting beams;
    private BoolSetting showDistance;
    private IntSetting maxDistance;

    public static volatile boolean ENABLED;
    public static volatile boolean SHOW_LABELS = true;
    public static volatile boolean SHOW_TRACERS = true;
    public static volatile boolean SHOW_BEAMS = true;
    public static volatile boolean SHOW_DISTANCE = true;
    public static volatile int MAX_DISTANCE = 2000;
    public static final List<Point> POINTS = new ArrayList<>();
    public static final int COLOR = 0xFF35D6FF;

    private boolean prevAdd, prevClear;
    private boolean loaded;

    public Waypoints() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        addKey = add(new KeybindSetting("Add Key", GLFW.GLFW_KEY_KP_ADD));
        clearKey = add(new KeybindSetting("Clear Key", GLFW.GLFW_KEY_KP_SUBTRACT));
        prefix = add(new TextSetting("Name Prefix", "WP", "WP"));
        labels = add(new BoolSetting("Labels", true));
        tracers = add(new BoolSetting("Tracers", true));
        beams = add(new BoolSetting("Beams", true));
        showDistance = add(new BoolSetting("Distance", true));
        maxDistance = add(new IntSetting("Max Distance", 2000, 64, 30000000));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("prestige-waypoints.txt");
    }

    private void load() {
        if (loaded) return;
        loaded = true;
        POINTS.clear();
        try {
            Path p = file();
            if (Files.exists(p)) {
                for (String line : Files.readAllLines(p)) {
                    String[] a = line.split("\\|");
                    if (a.length != 4) continue;
                    try {
                        POINTS.add(new Point(a[0], new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]))));
                    } catch (NumberFormatException ignored) {}
                }
            }
        } catch (IOException ignored) {}
        FinderData.clear("waypoint");
        for (Point pt : POINTS) FinderData.add("waypoint", pt.name(), pt.pos(), COLOR);
    }

    private void save() {
        try {
            Files.createDirectories(file().getParent());
            List<String> lines = new ArrayList<>();
            for (Point pt : POINTS) lines.add(pt.name() + "|" + pt.pos().getX() + "|" + pt.pos().getY() + "|" + pt.pos().getZ());
            Files.write(file(), lines);
        } catch (IOException ignored) {}
    }

    private void addPoint() {
        var mc = ModuleSupport.mc();
        if (mc.player == null) return;
        load();
        String name = prefix.getValue() + " " + (POINTS.size() + 1);
        Point pt = new Point(name, mc.player.getBlockPos());
        POINTS.add(pt);
        FinderData.add("waypoint", name, pt.pos(), COLOR);
        save();
        ModuleSupport.actionBar("Waypoint " + name + " set at " + pt.pos().getX() + ", " + pt.pos().getY() + ", " + pt.pos().getZ());
    }

    private void clearPoints() {
        load();
        POINTS.clear();
        FinderData.clear("waypoint");
        save();
        ModuleSupport.actionBar("Waypoints cleared");
    }

    @Override
    public void onEnable(Object[] args) {
        load();
        ENABLED = true;
    }

    @Override
    public void onDisable(Object[] args) {
        ENABLED = false;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.getWindow() == null) return;
        load();
        ENABLED = true;
        SHOW_LABELS = labels.getValue();
        SHOW_TRACERS = tracers.getValue();
        SHOW_BEAMS = beams.getValue();
        SHOW_DISTANCE = showDistance.getValue();
        MAX_DISTANCE = maxDistance.getValue();
        long handle = mc.getWindow().getHandle();
        boolean add = GLFW.glfwGetKey(handle, addKey.getValue()) == GLFW.GLFW_PRESS;
        boolean clear = GLFW.glfwGetKey(handle, clearKey.getValue()) == GLFW.GLFW_PRESS;
        if (add && !prevAdd && mc.currentScreen == null) addPoint();
        if (clear && !prevClear && mc.currentScreen == null) clearPoints();
        prevAdd = add;
        prevClear = clear;
    }
}
