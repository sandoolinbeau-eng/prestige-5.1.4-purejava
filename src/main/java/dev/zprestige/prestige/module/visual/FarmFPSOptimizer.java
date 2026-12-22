package dev.zprestige.prestige.module.visual;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.particle.ParticlesMode;

/**
 * Farm FPS Optimizer: applies low-cost vanilla render settings while enabled (particles, clouds, entity
 * shadows, biome blend, entity distance, mipmaps) and restores the usual defaults when disabled.
 */
public class FarmFPSOptimizer extends Module {
    private BoolSetting particles;
    private BoolSetting clouds;
    private BoolSetting entityShadows;
    private BoolSetting biomeBlend;
    private BoolSetting entityDistance;
    private BoolSetting mipmaps;
    private boolean applied;

    public FarmFPSOptimizer() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        particles = add(new BoolSetting("Particles", true));
        clouds = add(new BoolSetting("Clouds", true));
        entityShadows = add(new BoolSetting("Entity Shadows", true));
        biomeBlend = add(new BoolSetting("Biome Blend", true));
        entityDistance = add(new BoolSetting("Entity Distance", true));
        mipmaps = add(new BoolSetting("Mipmaps", false));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.options == null) return;
        if (particles.getValue()) mc.options.getParticles().setValue(ParticlesMode.MINIMAL);
        if (clouds.getValue()) mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        if (entityShadows.getValue()) mc.options.getEntityShadows().setValue(false);
        if (biomeBlend.getValue()) mc.options.getBiomeBlendRadius().setValue(0);
        if (entityDistance.getValue()) mc.options.getEntityDistanceScaling().setValue(0.5);
        if (mipmaps.getValue()) mc.options.getMipmapLevels().setValue(0);
        applied = true;
    }

    @Override
    public void onDisable(Object[] args) {
        var mc = ModuleSupport.mc();
        applied = false;
        if (mc.options == null) return;
        mc.options.getParticles().setValue(ParticlesMode.ALL);
        mc.options.getCloudRenderMode().setValue(CloudRenderMode.FANCY);
        mc.options.getEntityShadows().setValue(true);
        mc.options.getBiomeBlendRadius().setValue(2);
        mc.options.getEntityDistanceScaling().setValue(1.0);
        mc.options.getMipmapLevels().setValue(4);
    }
}
