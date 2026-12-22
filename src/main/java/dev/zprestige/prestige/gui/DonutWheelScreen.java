package dev.zprestige.prestige.gui;

import dev.zprestige.prestige.util.ModuleSupport;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Pure-Java radial command wheel (no ImGui / native UI). */
public class DonutWheelScreen extends Screen {
    private final List<String> commands = new ArrayList<>();
    private final int accent;
    private final int radius;
    private int centerX, centerY, hover = -1;

    public DonutWheelScreen(String commandsCsv, int radius, Color accent) {
        super(Text.literal("Donut Wheel"));
        for (String s : commandsCsv.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) commands.add(t);
        }
        this.radius = radius;
        this.accent = accent == null ? 0x8376FC : accent.getRGB();
    }

    @Override
    protected void init() {
        centerX = width / 2;
        centerY = height / 2;
    }

    private int segmentAt(double mouseX, double mouseY) {
        if (commands.isEmpty()) return -1;
        double dx = mouseX - centerX, dy = mouseY - centerY;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist > radius || dist < radius * 0.28) return -1;
        double deg = Math.toDegrees(Math.atan2(dy, dx));
        if (deg < 0) deg += 360;
        deg = (deg + 90) % 360;
        return Math.min(commands.size() - 1, (int) (deg / (360.0 / commands.size())));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        hover = segmentAt(mouseX, mouseY);
        int n = Math.max(1, commands.size());
        double step = 360.0 / n;
        int baseR = Math.max(40, (int) (radius * 0.32));
        // Filled ring built from small squares: platform independent, only DrawContext.fill is used.
        for (int i = 0; i < n; i++) {
            int col = (accent & 0x00FFFFFF) | 0xB0000000;
            if (i == hover) col = (accent & 0x00FFFFFF) | 0xF0000000;
            if ((i & 1) == 1) col = darken(col);
            double start = -90 + i * step;
            int samples = Math.max(12, (int) (step * 0.9));
            for (int s = 0; s <= samples; s++) {
                double rad = Math.toRadians(start + step * s / samples);
                int x = centerX + (int) (Math.cos(rad) * (radius - 3));
                int y = centerY + (int) (Math.sin(rad) * (radius - 3));
                ctx.fill(x - 6, y - 6, x + 6, y + 6, col);
                int xi = centerX + (int) (Math.cos(rad) * (radius * 0.38));
                int yi = centerY + (int) (Math.sin(rad) * (radius * 0.38));
                ctx.fill(xi - 5, yi - 5, xi + 5, yi + 5, col);
            }
        }
        // Centre disc
        ctx.fill(centerX - baseR, centerY - baseR, centerX + baseR, centerY + baseR, 0xE0181626);
        ctx.drawCenteredTextWithShadow(textRenderer, "DONUT", centerX, centerY - 10, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "WHEEL", centerX, centerY + 2, accent | 0xFF000000);
        for (int i = 0; i < n; i++) {
            double mid = Math.toRadians(-90 + (i + 0.5) * step);
            int tx = centerX + (int) (Math.cos(mid) * (radius * 0.70));
            int ty = centerY + (int) (Math.sin(mid) * (radius * 0.70));
            String label = commands.get(i);
            ctx.drawCenteredTextWithShadow(textRenderer, label, tx, ty - 4, i == hover ? 0xFFFFFF : 0xD8D4F5);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, hover < 0 ? "Click a segment to run it • Esc to close" : "/" + commands.get(hover), centerX, centerY + radius + 18, 0xAAAAAA);
    }

    private static int darken(int argb) {
        int r = ((argb >> 16) & 0xFF) * 3 / 4;
        int g = ((argb >> 8) & 0xFF) * 3 / 4;
        int b = (argb & 0xFF) * 3 / 4;
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            int idx = segmentAt(click.x(), click.y());
            if (idx >= 0) {
                String cmd = commands.get(idx);
                if (cmd.startsWith("chat:")) ModuleSupport.chat(cmd.substring(5).trim());
                else ModuleSupport.sendCommand(cmd);
                close();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
