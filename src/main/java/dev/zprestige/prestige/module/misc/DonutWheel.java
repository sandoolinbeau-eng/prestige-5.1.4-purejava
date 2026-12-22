package dev.zprestige.prestige.module.misc;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.ColorSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.TextSetting;
import dev.zprestige.prestige.gui.DonutWheelScreen;
import dev.zprestige.prestige.util.ModuleSupport;
import java.awt.Color;

/** Donut Wheel: opens a pure-Java radial command wheel for Donut SMP commands and actions. */
public class DonutWheel extends Module {
    private TextSetting commands;
    private IntSetting radius;
    private BoolSetting closeOnSelect;
    private ColorSetting color;

    public DonutWheel() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        commands = add(new TextSetting("Commands", "rtp,home,spawn,kit,shop,auction,ah,balance,baltop", "rtp,home,spawn"));
        radius = add(new IntSetting("Radius", 110, 70, 180));
        closeOnSelect = add(new BoolSetting("Close On Select", true));
        color = add(new ColorSetting("Color", new Color(131, 118, 252)));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Override
    public void onEnable(Object[] args) {
        var mc = ModuleSupport.mc();
        if (mc == null) return;
        mc.setScreen(new DonutWheelScreen(commands.getValue(), radius.getValue(), color.getValue()));
    }

    @Override
    public void onDisable(Object[] args) {
        var mc = ModuleSupport.mc();
        if (mc != null && mc.currentScreen instanceof DonutWheelScreen) mc.setScreen(null);
    }
}
