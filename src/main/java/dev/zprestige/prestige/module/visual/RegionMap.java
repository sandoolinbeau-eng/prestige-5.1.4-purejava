package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.ColorSetting;
import dev.zprestige.prestige.FloatSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import java.awt.Color;

/** Region Map: pure-Java HUD minimap / region readout (chunk, region and facing) with players and waypoints. */
public class RegionMap extends Module {
    private IntSetting size;
    private FloatSetting scale;
    private BoolSetting grid;
    private BoolSetting showPlayers;
    private BoolSetting showWaypoints;
    private ColorSetting color;

    public static volatile boolean ACTIVE;
    public static volatile int SIZE = 80;
    public static volatile float SCALE = 1.0F;
    public static volatile boolean GRID = true;
    public static volatile boolean PLAYERS = true;
    public static volatile boolean WAYPOINTS = true;
    public static volatile int COLOR = 0x8376FC;

    public RegionMap() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        size = add(new IntSetting("Size", 80, 50, 140));
        scale = add(new FloatSetting("Scale", 1.0F, 0.5F, 4.0F));
        grid = add(new BoolSetting("Grid", true));
        showPlayers = add(new BoolSetting("Players", true));
        showWaypoints = add(new BoolSetting("Waypoints", true));
        color = add(new ColorSetting("Color", new Color(131, 118, 252)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onDisable(Object[] args) {
        ACTIVE = false;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null) return;
        ACTIVE = true;
        SIZE = size.getValue();
        SCALE = scale.getValue();
        GRID = grid.getValue();
        PLAYERS = showPlayers.getValue();
        WAYPOINTS = showWaypoints.getValue();
        COLOR = color.getValue().getRGB();
    }
}
