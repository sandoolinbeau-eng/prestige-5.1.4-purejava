package dev.zprestige.prestige.gui;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.ui.bridge.Bridge;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Pure-Java ClickGUI (no ImGui, no native libraries). Renders with DrawContext quads and
 * the vanilla text renderer and drives {@link Bridge} live modules/settings directly.
 */
public class ClickGuiScreen extends Screen {
    private static final String[] CATEGORIES = {"Combat", "Misc", "Movement", "Visual", "Mace", "Spear", "World"};
    private static final int BG = 0xF0120F1E;
    private static final int PANEL = 0xE01B1730;
    private static final int PANEL_LIGHT = 0xE0241F3D;
    private static final int ACCENT = 0xFF8376FC;
    private static final int TEXT = 0xFFF2F0FF;
    private static final int MUTED = 0xFF9A94B8;
    private static final int ROW_H = 24;
    private static final int ROW_GAP = 3;
    private static final int SETTING_ROW = 28;

    private static final Color[] PALETTE = {
            new Color(131, 118, 252), new Color(53, 214, 255), new Color(90, 255, 170),
            new Color(255, 170, 60), new Color(255, 90, 120), new Color(190, 120, 255),
            new Color(255, 255, 255), new Color(120, 120, 140)
    };

    private String selectedCategory = "Combat";
    private String search = "";
    private boolean searchFocused;
    private Bridge.LiveModule selectedModule;
    private String selectedModuleName;
    private double moduleScroll, settingsScroll;
    private double settingsContentHeight;
    private Bridge.LiveSetting editingText, listeningKeybind, activeSlider;
    private boolean sliderRangeHigh;
    private int sliderX1, sliderX2;
    private String textBuffer = "";
    private int lastMouseX, lastMouseY;

    private static final class Hit {
        final String kind;
        final Object ref;
        final int arg;
        final int x1, y1, x2, y2;

        Hit(String kind, Object ref, int arg, int x1, int y1, int x2, int y2) {
            this.kind = kind;
            this.ref = ref;
            this.arg = arg;
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
        }

        boolean inside(double x, double y) {
            return x >= x1 && x <= x2 && y >= y1 && y <= y2;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final List<Bridge.LiveModule> visible = new ArrayList<>();
    private int listTop, listBottom, listX1, listX2;
    private int settingsX1, settingsY1, settingsX2, settingsY2;
    private int settingsViewTop, settingsViewBottom;

    public ClickGuiScreen() {
        super(Text.literal("Prestige"));
    }

    /** Legacy entrypoint used by the old ImGui bridge: opens this screen. */
    public void a(Object[] args) {
        if (client != null) client.setScreen(this);
    }

    private Bridge.LiveModule selected() {
        if (selectedModule != null) return selectedModule;
        if (selectedModuleName != null) {
            for (Bridge.LiveModule m : Bridge.modules()) {
                if (m.name.equals(selectedModuleName)) {
                    selectedModule = m;
                    break;
                }
            }
        }
        return selectedModule;
    }

    @Override
    protected void init() {
        Bridge.bind();
        if (selectedModuleName != null) selected();
        super.init();
    }

    private List<Bridge.LiveModule> visibleModules() {
        List<Bridge.LiveModule> out = new ArrayList<>();
        String q = search.trim().toLowerCase();
        for (Bridge.LiveModule m : Bridge.modules()) {
            if (!q.isEmpty()) {
                if (m.name.toLowerCase().contains(q) || m.desc.toLowerCase().contains(q) || m.category.toLowerCase().contains(q)) out.add(m);
            } else if (m.category.equalsIgnoreCase(selectedCategory)) {
                out.add(m);
            }
        }
        out.sort(Comparator.comparing(m -> m.name.toLowerCase()));
        return out;
    }

    private int categoryCount(String cat) {
        int n = 0;
        for (Bridge.LiveModule m : Bridge.modules()) if (m.category.equalsIgnoreCase(cat)) n++;
        return n;
    }

    private static String keyName(int code) {
        if (code <= 0) return "NONE";
        if (code > 9994) return "MOUSE " + (9999 - code);
        String name = GLFW.glfwGetKeyName(code, 0);
        return name == null ? "KEY " + code : name.toUpperCase();
    }

    private static int keyCode(Bridge.LiveSetting s) {
        if (s == null) return -1;
        Object v = s.value();
        return v instanceof Number n ? n.intValue() : -1;
    }

    private static float asFloat(Object v) {
        return v instanceof Number n ? n.floatValue() : 0.0F;
    }

    private static int asInt(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }

    private static boolean asBool(Object v) {
        return v instanceof Boolean b && b;
    }

    private List<String> wrapText(String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        if (text == null) return lines;
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (line.length() > 0 && line.length() + 1 + word.length() > maxChars) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            if (line.length() > 0) lines.add(line.toString());
        }
        return lines;
    }

    private int settingRowHeight(Bridge.LiveSetting s) {
        return switch (s.type) {
            case "FloatSetting", "IntSetting", "RangeSetting" -> 34;
            case "MultiSetting" -> Math.max(SETTING_ROW, 18 + s.options().length * 18);
            case "TextSetting" -> 32;
            default -> SETTING_ROW;
        };
    }

    private void rebuildHits() {
        hits.clear();
        visible.clear();
        visible.addAll(visibleModules());
        int left = 18, top = 18;
        int rightPanelW = Math.min(260, Math.max(200, width / 3));
        int sidebarW = 118;
        int sidebarX = left;
        int rightX = width - rightPanelW - left;
        int rightX2 = rightX + rightPanelW;
        int mainX = sidebarX + sidebarW + 10;
        int mainW = Math.max(120, rightX - mainX - 10);
        int mainTop = top, mainBottom = height - top;
        listTop = mainTop + 44;
        listBottom = mainBottom - 8;
        listX1 = mainX + 8;
        listX2 = mainX + mainW - 8;

        // Sidebar categories
        int cy = mainTop + 8;
        for (String cat : CATEGORIES) {
            hits.add(new Hit("category", cat, 0, sidebarX + 6, cy, sidebarX + sidebarW - 6, cy + 24));
            cy += 28;
        }
        hits.add(new Hit("hudEditor", null, 0, sidebarX + 6, mainBottom - 34, sidebarX + sidebarW - 6, mainBottom - 10));

        // Search field
        hits.add(new Hit("search", null, 0, mainX + 8, mainTop + 8, mainX + mainW - 8, mainTop + 30));

        // Module rows (clipped to the viewport)
        int y = listTop - (int) moduleScroll;
        for (Bridge.LiveModule m : visible) {
            if (y + 20 >= listTop && y <= listBottom) {
                hits.add(new Hit("module", m, 0, listX1, y, listX2 - 26, y + 20));
                hits.add(new Hit("moduleOpen", m, 0, listX2 - 24, y, listX2, y + 20));
            }
            y += ROW_H + ROW_GAP;
        }
        int contentH = visible.size() * (ROW_H + ROW_GAP);
        double maxScroll = Math.max(0, contentH - (listBottom - listTop));
        if (moduleScroll > maxScroll) moduleScroll = maxScroll;
        if (moduleScroll < 0) moduleScroll = 0;

        // Settings panel
        settingsX1 = rightX;
        settingsX2 = rightX2;
        settingsY1 = mainTop;
        settingsY2 = mainBottom;
        settingsViewTop = mainTop + 42;
        settingsViewBottom = mainBottom - 8;
        Bridge.LiveModule sel = selected();
        settingsContentHeight = 0;
        if (sel != null) {
            List<Bridge.LiveSetting> list = new ArrayList<>();
            Bridge.LiveSetting kb = sel.keybind();
            if (kb != null) list.add(kb);
            list.addAll(sel.settings());
            int sy = settingsViewTop - (int) settingsScroll;
            for (Bridge.LiveSetting s : list) {
                int h = settingRowHeight(s);
                if (s.type.equals("MultiSetting")) {
                    String[] opts = s.options();
                    boolean[] flags = s.flags();
                    sy += 16;
                    for (int i = 0; i < opts.length; i++) {
                        if (sy + 16 >= settingsViewTop && sy <= settingsViewBottom) {
                            hits.add(new Hit("multi", s, i, settingsX1 + 10, sy, settingsX2 - 10, sy + 16));
                        }
                        sy += 18;
                    }
                    sy += 2;
                } else {
                    if (sy + h - 4 >= settingsViewTop && sy <= settingsViewBottom) {
                        hits.add(new Hit("setting", s, 0, settingsX1 + 10, sy, settingsX2 - 10, sy + h - 4));
                    }
                    sy += h;
                }
                settingsContentHeight += h;
            }
            double smax = Math.max(0, settingsContentHeight - (settingsViewBottom - settingsViewTop) - 6);
            if (settingsScroll > smax) settingsScroll = smax;
            if (settingsScroll < 0) settingsScroll = 0;
        } else {
            settingsScroll = 0;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float deltaTicks) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        rebuildHits();

        ctx.fill(0, 0, width, height, 0x99000000);
        // Panel backgrounds
        ctx.fill(18, 18, width - 18, height - 18, BG);
        ctx.fill(140, 18, width - 18 - Math.min(260, Math.max(200, width / 3)) - 10, height - 18, PANEL);
        Bridge.LiveModule sel = selected();
        ctx.fill(width - 18 - Math.min(260, Math.max(200, width / 3)), 18, width - 18, height - 18, PANEL);
        ctx.fill(18, 18, 136, height - 18, PANEL);

        ctx.drawTextWithShadow(textRenderer, "PRESTIGE", 28, 26, ACCENT);
        ctx.drawTextWithShadow(textRenderer, "5.1.4", 92, 26, MUTED);

        for (Hit h : hits) {
            boolean hover = h.inside(mouseX, mouseY);
            drawHit(ctx, h, hover, mouseX, mouseY);
        }

        // Setting description footer
        Bridge.LiveSetting hoveredSetting = null;
        for (Hit h : hits) {
            if ((h.kind.equals("setting") || h.kind.equals("multi")) && h.inside(mouseX, mouseY)) {
                hoveredSetting = (Bridge.LiveSetting) h.ref;
                break;
            }
        }
        if (hoveredSetting != null && hoveredSetting.desc != null && !hoveredSetting.desc.isEmpty()) {
            int bx = settingsX1 + 8;
            int by = settingsY2 - 16;
            int bw = settingsX2 - settingsX1 - 16;
            ctx.fill(bx - 4, by - 3, bx + bw + 4, by + 11, 0xF0100E18);
            String desc = hoveredSetting.desc;
            if (textRenderer.getWidth(desc) > bw) {
                while (desc.length() > 4 && textRenderer.getWidth(desc + "...") > bw) desc = desc.substring(0, desc.length() - 1);
                desc = desc + "...";
            }
            ctx.drawTextWithShadow(textRenderer, desc, bx, by, MUTED);
        }
    }

    private void drawHit(DrawContext ctx, Hit h, boolean hover, int mouseX, int mouseY) {
        switch (h.kind) {
            case "category" -> {
                String cat = (String) h.ref;
                boolean active = search.isBlank() && cat.equalsIgnoreCase(selectedCategory);
                ctx.fill(h.x1, h.y1, h.x2, h.y2, active ? ACCENT : (hover ? PANEL_LIGHT : 0x40241F3D));
                ctx.drawTextWithShadow(textRenderer, cat, h.x1 + 8, h.y1 + 8, active ? 0xFFFFFFFF : TEXT);
                String count = String.valueOf(categoryCount(cat));
                ctx.drawTextWithShadow(textRenderer, count, h.x2 - 6 - textRenderer.getWidth(count), h.y1 + 8, active ? 0xFFE6E2FF : MUTED);
            }
            case "hudEditor" -> {
                ctx.fill(h.x1, h.y1, h.x2, h.y2, hover ? ACCENT : PANEL_LIGHT);
                ctx.drawCenteredTextWithShadow(textRenderer, "HUD Editor", (h.x1 + h.x2) / 2, h.y1 + 6, 0xFFFFFFFF);
            }
            case "search" -> {
                ctx.fill(h.x1, h.y1, h.x2, h.y2, 0xFF0E0C18);
                ctx.fill(h.x1, h.y2 - 1, h.x2, h.y2, searchFocused ? ACCENT : 0xFF3A335E);
                String txt = search.isEmpty() ? (searchFocused ? "|" : "Search modules...") : search + (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
                ctx.drawTextWithShadow(textRenderer, txt, h.x1 + 6, h.y1 + 7, search.isEmpty() ? MUTED : TEXT);
            }
            case "module", "moduleOpen" -> {
                Bridge.LiveModule m = (Bridge.LiveModule) h.ref;
                boolean enabled = m.enabled();
                boolean isSel = m == selected();
                if (h.kind.equals("module")) {
                    int bg = enabled ? (hover ? 0xFF3B3280 : 0xFF2E2866) : (hover ? PANEL_LIGHT : 0x80201B33);
                    ctx.fill(h.x1, h.y1, h.x2, h.y2, bg);
                    if (isSel) {
                        ctx.fill(h.x1, h.y1, h.x1 + 2, h.y2, ACCENT);
                    }
                    int dot = enabled ? ACCENT : 0xFF514A70;
                    ctx.fill(h.x1 + 8, h.y1 + 7, h.x1 + 14, h.y1 + 13, dot);
                    ctx.drawTextWithShadow(textRenderer, m.name, h.x1 + 20, h.y1 + 6, enabled ? 0xFFFFFFFF : TEXT);
                    int k = keyCode(m.keybind());
                    if (k > 0) {
                        String ks = keyName(k);
                        ctx.drawTextWithShadow(textRenderer, ks, h.x2 - 6 - textRenderer.getWidth(ks), h.y1 + 6, MUTED);
                    }
                } else {
                    ctx.fill(h.x1, h.y1, h.x2, h.y2, hover ? 0xFF3B3280 : 0xFF2A244A);
                    ctx.drawCenteredTextWithShadow(textRenderer, "...", (h.x1 + h.x2) / 2, h.y1 + 6, TEXT);
                }
            }
            case "setting" -> drawSetting(ctx, (Bridge.LiveSetting) h.ref, h, hover);
            case "multi" -> {
                Bridge.LiveSetting s = (Bridge.LiveSetting) h.ref;
                String[] opts = s.options();
                boolean[] flags = s.flags();
                if (h.arg < opts.length) {
                    boolean on = h.arg < flags.length && flags[h.arg];
                    ctx.fill(h.x1, h.y1, h.x2, h.y2, hover ? PANEL_LIGHT : 0x60201B33);
                    ctx.fill(h.x1 + 4, h.y1 + 3, h.x1 + 14, h.y1 + 13, on ? ACCENT : 0xFF0E0C18);
                    if (on) ctx.fill(h.x1 + 7, h.y1 + 6, h.x1 + 11, h.y1 + 10, 0xFFFFFFFF);
                    ctx.drawTextWithShadow(textRenderer, opts[h.arg], h.x1 + 20, h.y1 + 4, on ? 0xFFFFFFFF : TEXT);
                }
            }
            default -> {}
        }
    }

    private void drawSetting(DrawContext ctx, Bridge.LiveSetting s, Hit h, boolean hover) {
        boolean rowHover = hover;
        if (rowHover && !s.type.equals("BoolSetting")) ctx.fill(h.x1, h.y1, h.x2, h.y2, 0x30241F3D);
        if (s.type.equals("BoolSetting")) {
            ctx.fill(h.x1, h.y1, h.x2, h.y2, rowHover ? PANEL_LIGHT : 0x40201B33);
            boolean on = asBool(s.value());
            ctx.drawTextWithShadow(textRenderer, s.name, h.x1 + 6, h.y1 + 8, TEXT);
            int sx = h.x2 - 34, sy = h.y1 + 7;
            ctx.fill(sx, sy, sx + 26, sy + 12, on ? ACCENT : 0xFF3A335E);
            ctx.fill(on ? sx + 15 : sx + 2, sy + 2, on ? sx + 24 : sx + 11, sy + 10, 0xFFFFFFFF);
            return;
        }
        if (s.type.equals("FloatSetting") || s.type.equals("IntSetting") || s.type.equals("RangeSetting")) {
            float[] b = s.bounds();
            float min = b[0], max = b[1];
            float span = Math.max(0.0001F, max - min);
            boolean range = s.type.equals("RangeSetting");
            float low = range ? s.rangeLow() : asFloat(s.value());
            float high = range ? s.rangeHigh() : low;
            boolean intType = s.type.equals("IntSetting");
            String val = range ? num(low, intType) + " - " + num(high, intType) : num(low, intType);
            ctx.drawTextWithShadow(textRenderer, s.name, h.x1 + 6, h.y1 + 4, TEXT);
            ctx.drawTextWithShadow(textRenderer, val, h.x2 - 6 - textRenderer.getWidth(val), h.y1 + 4, hover ? ACCENT : MUTED);
            int tx1 = h.x1 + 6, tx2 = h.x2 - 6, ty = h.y1 + 21;
            ctx.fill(tx1, ty, tx2, ty + 5, 0xFF0E0C18);
            float lf = Math.max(0, Math.min(1, (low - min) / span));
            float hf = Math.max(0, Math.min(1, (high - min) / span));
            int lx = tx1 + (int) (lf * (tx2 - tx1));
            int hx = tx1 + (int) (hf * (tx2 - tx1));
            if (range) ctx.fill(lx, ty, Math.max(lx + 1, hx), ty + 5, 0xFF5E54D8);
            else ctx.fill(tx1, ty, Math.max(tx1 + 1, lx), ty + 5, ACCENT);
            ctx.fill(lx - 2, ty - 3, lx + 3, ty + 8, 0xFFFFFFFF);
            if (range) ctx.fill(hx - 2, ty - 3, hx + 3, ty + 8, 0xFFFFFFFF);
            return;
        }
        if (s.type.equals("EnumSetting")) {
            ctx.fill(h.x1, h.y1, h.x2, h.y2, rowHover ? PANEL_LIGHT : 0x40201B33);
            ctx.drawTextWithShadow(textRenderer, s.name, h.x1 + 6, h.y1 + 8, TEXT);
            String v = String.valueOf(s.value());
            ctx.drawTextWithShadow(textRenderer, "< " + v + " >", h.x2 - 6 - textRenderer.getWidth("< " + v + " >"), h.y1 + 8, hover ? ACCENT : MUTED);
            return;
        }
        if (s.type.equals("ColorSetting")) {
            ctx.fill(h.x1, h.y1, h.x2, h.y2, rowHover ? PANEL_LIGHT : 0x40201B33);
            ctx.drawTextWithShadow(textRenderer, s.name, h.x1 + 6, h.y1 + 8, TEXT);
            Object v = s.value();
            int rgb = v instanceof Color c ? (c.getRGB() & 0x00FFFFFF) | 0xFF000000 : ACCENT;
            ctx.fill(h.x2 - 34, h.y1 + 6, h.x2 - 6, h.y1 + 18, rgb);
            ctx.drawTextWithShadow(textRenderer, "Click to cycle", h.x2 - 98, h.y1 + 8, MUTED);
            return;
        }
        if (s.type.equals("TextSetting")) {
            ctx.fill(h.x1, h.y1, h.x2, h.y2, rowHover ? PANEL_LIGHT : 0x40201B33);
            ctx.drawTextWithShadow(textRenderer, s.name, h.x1 + 6, h.y1 + 4, TEXT);
            boolean editing = s == editingText;
            String txt = editing ? textBuffer + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "") : String.valueOf(s.value());
            ctx.fill(h.x1 + 6, h.y1 + 15, h.x2 - 6, h.y2 - 2, 0xFF0E0C18);
            if (editing) ctx.fill(h.x1 + 6, h.y2 - 3, h.x2 - 6, h.y2 - 2, ACCENT);
            String shown = txt;
            while (shown.length() > 2 && textRenderer.getWidth(shown) > (h.x2 - h.x1 - 18)) shown = shown.substring(1);
            ctx.drawTextWithShadow(textRenderer, shown, h.x1 + 9, h.y1 + 18, editing ? 0xFFFFFFFF : TEXT);
            return;
        }
        if (s.type.equals("KeybindSetting")) {
            ctx.fill(h.x1, h.y1, h.x2, h.y2, rowHover ? PANEL_LIGHT : 0x40201B33);
            ctx.drawTextWithShadow(textRenderer, s.name, h.x1 + 6, h.y1 + 8, TEXT);
            boolean listening = s == listeningKeybind;
            String txt = listening ? "Press a key..." : keyName(keyCode(s));
            ctx.drawTextWithShadow(textRenderer, txt, h.x2 - 6 - textRenderer.getWidth(txt), h.y1 + 8, listening ? ACCENT : MUTED);
            return;
        }
        // Unknown setting type: display name + value text.
        ctx.fill(h.x1, h.y1, h.x2, h.y2, rowHover ? PANEL_LIGHT : 0x40201B33);
        ctx.drawTextWithShadow(textRenderer, s.name + ": " + s.value(), h.x1 + 6, h.y1 + 8, TEXT);
    }

    private static String num(float v, boolean integer) {
        return integer ? String.valueOf(Math.round(v)) : String.format("%.1f", v);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        rebuildHits();
        double mx = click.x(), my = click.y();
        int button = click.button();
        for (Hit h : hits) {
            if (!h.inside(mx, my)) continue;
            switch (h.kind) {
                case "category" -> {
                    selectedCategory = (String) h.ref;
                    search = "";
                    searchFocused = false;
                    moduleScroll = 0;
                    return true;
                }
                case "hudEditor" -> {
                    if (Prestige.l != null) client.setScreen(Prestige.l);
                    return true;
                }
                case "search" -> {
                    searchFocused = true;
                    editingText = null;
                    listeningKeybind = null;
                    return true;
                }
                case "module" -> {
                    Bridge.LiveModule m = (Bridge.LiveModule) h.ref;
                    if (button == 0) {
                        m.setEnabled(!m.enabled());
                    } else if (button == 1) {
                        selectedModule = m;
                        selectedModuleName = m.name;
                        settingsScroll = 0;
                    }
                    return true;
                }
                case "moduleOpen" -> {
                    Bridge.LiveModule m = (Bridge.LiveModule) h.ref;
                    selectedModule = m;
                    selectedModuleName = m.name;
                    settingsScroll = 0;
                    editingText = null;
                    listeningKeybind = null;
                    return true;
                }
                case "multi" -> {
                    Bridge.LiveSetting s = (Bridge.LiveSetting) h.ref;
                    String[] opts = s.options();
                    if (h.arg < opts.length) {
                        boolean[] flags = s.flags();
                        boolean on = h.arg < flags.length && flags[h.arg];
                        s.setFlag(opts[h.arg], !on);
                    }
                    return true;
                }
                case "setting" -> {
                    Bridge.LiveSetting s = (Bridge.LiveSetting) h.ref;
                    Bridge.LiveSetting prevEdit = editingText, prevListen = listeningKeybind;
                    editingText = null;
                    listeningKeybind = null;
                    searchFocused = false;
                    boolean right = button == 1;
                    switch (s.type) {
                        case "BoolSetting" -> {
                            if (!right) s.set(!asBool(s.value()));
                        }
                        case "FloatSetting", "IntSetting", "RangeSetting" -> {
                            activeSlider = s;
                            sliderX1 = h.x1 + 6;
                            sliderX2 = h.x2 - 6;
                            float[] b = s.bounds();
                            float frac = (float) Math.max(0, Math.min(1, (mx - sliderX1) / Math.max(1, sliderX2 - sliderX1)));
                            if (s.type.equals("RangeSetting")) {
                                float lf = (s.rangeLow() - b[0]) / Math.max(0.0001F, b[1] - b[0]);
                                float hf = (s.rangeHigh() - b[0]) / Math.max(0.0001F, b[1] - b[0]);
                                sliderRangeHigh = Math.abs(frac - hf) < Math.abs(frac - lf);
                            }
                            applySlider(s, frac);
                        }
                        case "EnumSetting" -> {
                            String[] opts = s.options();
                            if (opts.length > 0) {
                                int idx = 0;
                                for (int i = 0; i < opts.length; i++) if (opts[i].equalsIgnoreCase(String.valueOf(s.value()))) idx = i;
                                idx = right ? (idx - 1 + opts.length) % opts.length : (idx + 1) % opts.length;
                                s.set(opts[idx]);
                            }
                        }
                        case "ColorSetting" -> {
                            Object v = s.value();
                            if (v instanceof Color c) {
                                int idx = -1;
                                for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i].getRGB() == c.getRGB()) idx = i;
                                int next = right ? (idx - 1 + PALETTE.length) % PALETTE.length : (idx + 1) % PALETTE.length;
                                s.set(PALETTE[next]);
                            }
                        }
                        case "TextSetting" -> {
                            editingText = s;
                            textBuffer = String.valueOf(s.value());
                        }
                        case "KeybindSetting" -> listeningKeybind = s;
                        default -> {}
                    }
                    if (prevEdit != null && prevEdit != editingText && editingText == null) {
                        // keep the previously edited value as typed
                    }
                    if (prevListen != null && prevListen != listeningKeybind) {
                        // cancelled listening
                    }
                    return true;
                }
                default -> {}
            }
        }
        // Clicked empty space: stop editing/listening/search focus
        activeSlider = null;
        searchFocused = false;
        editingText = null;
        listeningKeybind = null;
        return super.mouseClicked(click, doubled);
    }

    private void applySlider(Bridge.LiveSetting s, float frac) {
        float[] b = s.bounds();
        float min = b[0], max = b[1];
        float v = min + frac * (max - min);
        switch (s.type) {
            case "FloatSetting" -> s.set(v);
            case "IntSetting" -> s.set(Math.round(v));
            case "RangeSetting" -> {
                if (sliderRangeHigh) {
                    s.setRangeHigh(Math.max(v, s.rangeLow()));
                    if (s.rangeHigh() < s.rangeLow()) s.setRangeLow(s.rangeHigh());
                } else {
                    s.setRangeLow(Math.min(v, s.rangeHigh()));
                    if (s.rangeLow() > s.rangeHigh()) s.setRangeHigh(s.rangeLow());
                    // ensure correct order
                    float low = s.rangeLow(), high = s.rangeHigh();
                    if (low > high) { s.setRangeLow(high); s.setRangeHigh(low); }
                }
            }
            default -> {}
        }
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (activeSlider != null) {
            double x = click.x();
            float frac = (float) Math.max(0, Math.min(1, (x - sliderX1) / Math.max(1, sliderX2 - sliderX1)));
            applySlider(activeSlider, frac);
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        activeSlider = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        rebuildHits();
        double delta = verticalAmount * 24.0;
        if (mouseX >= settingsX1 && mouseX <= settingsX2 && mouseY >= settingsY1 && mouseY <= settingsY2 && selected() != null) {
            settingsScroll -= delta;
            double max = Math.max(0, settingsContentHeight - (settingsViewBottom - settingsViewTop) - 6);
            settingsScroll = Math.max(0, Math.min(max, settingsScroll));
            return true;
        }
        if (mouseX >= listX1 && mouseX <= listX2 && mouseY >= listTop && mouseY <= listBottom) {
            moduleScroll -= delta;
            double max = Math.max(0, visible.size() * (ROW_H + ROW_GAP) - (listBottom - listTop));
            moduleScroll = Math.max(0, Math.min(max, moduleScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (listeningKeybind != null) {
            listeningKeybind.set(key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE ? -1 : key);
            listeningKeybind = null;
            return true;
        }
        if (editingText != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!textBuffer.isEmpty()) textBuffer = textBuffer.substring(0, textBuffer.length() - 1);
                editingText.set(textBuffer);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
                editingText.set(textBuffer);
                editingText = null;
                return true;
            }
            return true;
        }
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
                moduleScroll = 0;
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
                if (key == GLFW.GLFW_KEY_ESCAPE && search.isEmpty()) searchFocused = false;
                else searchFocused = false;
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (editingText != null) {
            if (input.isValidChar()) {
                textBuffer += input.asString();
                editingText.set(textBuffer);
            }
            return true;
        }
        if (searchFocused) {
            if (input.isValidChar()) {
                search += input.asString();
                moduleScroll = 0;
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
