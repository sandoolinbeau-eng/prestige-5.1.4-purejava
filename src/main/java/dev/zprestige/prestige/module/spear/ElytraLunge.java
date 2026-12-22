package dev.zprestige.prestige.module.spear;

import dev.zprestige.prestige.BoolSetting;
import dev.zprestige.prestige.IntSetting;
import dev.zprestige.prestige.Module;
import dev.zprestige.prestige.RangeSetting;
import dev.zprestige.prestige.Subscribe;
import dev.zprestige.prestige.event.TickEvent19;
import dev.zprestige.prestige.util.ModuleSupport;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;

/** Elytra Lunge: performs a spear lunge (the 1.21.11 piercing-weapon stab) while gliding with an elytra. */
public class ElytraLunge extends Module {
    private RangeSetting delay;
    private BoolSetting requireGliding;
    private BoolSetting autoSwitch;
    private IntSetting minHunger;
    private long next;

    public ElytraLunge() {
        dev.zprestige.prestige.ui.bridge.Bootstrap.pre(this);
        delay = add(new RangeSetting("Delay", 600.0F, 900.0F, 100.0F, 3000.0F));
        requireGliding = add(new BoolSetting("Require Elytra", true));
        autoSwitch = add(new BoolSetting("Auto Switch", true));
        minHunger = add(new IntSetting("Min Hunger", 6, 0, 20));
    }

    private <T extends dev.zprestige.prestige.Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    private int findSpear() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = ModuleSupport.mc().player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isIn(ItemTags.SPEARS)) return i;
        }
        return -1;
    }

    @Subscribe
    public void onTick(TickEvent19 event) {
        var mc = ModuleSupport.mc();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        long now = ModuleSupport.now();
        if (now < next) return;
        if (minHunger.getValue() > 0 && mc.player.getHungerManager().getFoodLevel() < minHunger.getValue()) return;
        if (requireGliding.getValue() && !mc.player.isGliding()) return;
        if (mc.player.isUsingItem()) return;
        int spear = findSpear();
        if (spear < 0) return;
        if (mc.interactionManager.isFlyingLocked()) return;
        int previous = ModuleSupport.selectedSlot();
        if (autoSwitch.getValue() && previous != spear) ModuleSupport.selectSlot(spear);
        ItemStack stack = mc.player.getMainHandStack();
        if (!stack.isIn(ItemTags.SPEARS)) return;
        PiercingWeaponComponent component = stack.get(DataComponentTypes.PIERCING_WEAPON);
        if (component == null) return;
        mc.interactionManager.attackWithPiercingWeapon(component);
        ModuleSupport.stab();
        mc.player.swingHand(Hand.MAIN_HAND);
        float low = Math.max(50.0F, delay.getLow());
        float high = Math.max(low, delay.getHigh());
        next = now + (long) (low + Math.random() * (high - low));
        if (!autoSwitch.getValue() && previous >= 0) ModuleSupport.selectSlot(previous);
    }
}
