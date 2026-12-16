package dev.basefinder.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.basefinder.config.ConfigManager;
import dev.basefinder.module.Category;
import dev.basefinder.module.Module;
import dev.basefinder.module.ModuleManager;
import dev.basefinder.modules.ClientSettings;
import dev.basefinder.setting.*;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class ClickGuiScreen extends Screen {
    private static final int BG = 0xF20E0F14, PANEL = 0xFF14151C, CARD = 0xFF1A1C25, HOVER = 0xFF222431,
            LINE = 0xFF2A2D3A, TEXT = 0xFFEDEEF3, DIM = 0xFF8A8E9E;
    private static final String[] TABS = {"Modules", "HUD", "Configs", "Settings"};

    /** A clickable area, rebuilt every frame. */
    private record Hit(int x, int y, int w, int h, IntConsumer action) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final Map<ColorSetting, float[]> hsb = new HashMap<>();
    private int tab;
    private Category category = Category.BASE_FINDING;
    private Module selected;
    private String search = "", configName = "profile1";
    private KeySetting listening;
    private BiConsumer<Double, Double> drag;
    private ModeSetting openMode;
    private int scroll, maxScroll;
    private int clipTop, clipBottom;

    public ClickGuiScreen() { super(Component.literal("BaseFinder")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { g.fill(0, 0, width, height, 0x70000000); }
    @Override public void removed() { ConfigManager.save(ConfigManager.DEFAULT); }

    private int accent() { return ClientSettings.accent.argb(1); }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + 2, y + h - 2, color);
        g.fill(x + w - 2, y + 2, x + w, y + h - 2, color);
    }

    private void text(GuiGraphics g, String s, int x, int y, int color) { g.drawString(font, s, x, y, color, false); }

    private String trim(String s, int w) {
        return font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - font.width("...")) + "...";
    }

    private void hit(int x, int y, int w, int h, IntConsumer action) {
        int top = Math.max(y, clipTop), bottom = Math.min(y + h, clipBottom);
        if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, action));
    }

    private void go(Runnable change) {
        change.run();
        scroll = 0;
        selected = null;
        listening = null;
        openMode = null;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        hits.clear();
        clipTop = 0;
        clipBottom = height;
        int w = Math.min(width - 16, 560), h = Math.min(height - 16, 330);
        int x = (width - w) / 2, y = (height - h) / 2;
        rounded(g, x, y, w, h, BG);

        g.fill(x, y + 27, x + w, y + 28, LINE);
        g.fill(x + 8, y + 8, x + 20, y + 20, accent());
        text(g, "BaseFinder", x + 25, y + 10, TEXT);
        int tx = x + 100;
        for (int i = 0; i < TABS.length; i++) {
            int index = i, tw = font.width(TABS[i]) + 16;
            if (tab == i) g.fill(tx, y + 25, tx + tw, y + 27, accent());
            text(g, TABS[i], tx + 8, y + 10, tab == i ? TEXT : DIM);
            hit(tx, y, tw, 27, b -> go(() -> tab = index));
            tx += tw;
        }
        text(g, "X", x + w - 16, y + 10, DIM);
        hit(x + w - 24, y + 4, 20, 20, b -> onClose());

        int left = x;
        if (tab == 0) {
            left = x + 118;
            g.fill(left, y + 28, left + 1, y + h, LINE);
            text(g, "CATEGORIES", x + 10, y + 36, DIM);
            int cy = y + 50;
            for (Category c : new Category[]{Category.BASE_FINDING, Category.VISUALS}) {
                List<Module> list = ModuleManager.INSTANCE.in(c);
                long on = list.stream().filter(Module::isEnabled).count();
                if (c == category) {
                    rounded(g, x + 6, cy, 106, 22, HOVER);
                    g.fill(x + 6, cy + 4, x + 8, cy + 18, accent());
                }
                g.renderItem(new ItemStack(c.icon), x + 11, cy + 3);
                text(g, trim(c.title, 62), x + 30, cy + 7, c == category ? TEXT : DIM);
                String count = on > 0 ? on + "/" + list.size() : String.valueOf(list.size());
                text(g, count, x + 108 - font.width(count), cy + 7, on > 0 ? accent() : DIM);
                hit(x + 6, cy, 106, 22, b -> go(() -> category = c));
                cy += 25;
            }
        }

        int cx = left + 10, cw = x + w - 10 - cx, top = y + 36;
        if (selected != null) {
            text(g, "< Back", cx, top, accent());
            hit(cx, top - 3, 44, 14, b -> go(() -> {}));
            text(g, selected.name, cx + 52, top, TEXT);
            toggle(g, cx + cw - 24, top - 2, selected);
            scrollArea(g, cx, top + 16, cw, y + h - 6, () -> drawSettings(g, cx, top + 16 - scroll, cw, selected));
        } else if (tab == 2) {
            drawConfigs(g, cx, top, cw);
        } else {
            Category shown = tab == 0 ? category : tab == 1 ? Category.HUD : Category.CLIENT;
            List<Module> all = ModuleManager.INSTANCE.in(shown);
            long on = all.stream().filter(Module::isEnabled).count();
            text(g, trim(shown.title + " • " + on + " on • " + all.size() + " modules", cw - 130), cx, top, TEXT);
            rounded(g, cx + cw - 124, top - 4, 124, 16, CARD);
            text(g, search.isEmpty() ? "Search modules" : trim(search, 110) + "_", cx + cw - 119, top,
                    search.isEmpty() ? DIM : TEXT);
            List<Module> list = all.stream()
                    .filter(m -> m.name.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))).toList();
            int gridTop = top + 18;
            scrollArea(g, cx, gridTop, cw, y + h - 6, () -> drawCards(g, cx, gridTop - scroll, cw, list, mx, my));
        }
    }

    private interface Content { int draw(); }

    private void scrollArea(GuiGraphics g, int x, int top, int w, int bottom, Content content) {
        clipTop = top;
        clipBottom = bottom;
        g.enableScissor(x, top, x + w, bottom);
        int height = content.draw();
        g.disableScissor();
        maxScroll = Math.max(0, height - (bottom - top));
        scroll = Math.min(scroll, maxScroll);
        clipTop = 0;
        clipBottom = this.height;
    }

    private void toggle(GuiGraphics g, int x, int y, Module m) {
        rounded(g, x, y, 22, 11, m.isEnabled() ? accent() : LINE);
        rounded(g, m.isEnabled() ? x + 12 : x + 1, y + 1, 9, 9, 0xFFFFFFFF);
        hit(x, y - 2, 22, 15, b -> m.setEnabled(!m.isEnabled()));
    }

    private int drawCards(GuiGraphics g, int x, int y, int w, List<Module> list, int mx, int my) {
        int cw = (w - 6) / 2;
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int px = x + (i % 2) * (cw + 6), py = y + (i / 2) * 42;
            boolean over = mx >= px && mx < px + cw && my >= py && my < py + 36;
            if (m.isEnabled()) rounded(g, px - 1, py - 1, cw + 2, 38, accent() & 0x80FFFFFF);
            rounded(g, px, py, cw, 36, over ? HOVER : CARD);
            if (m.isEnabled()) g.fill(px, py + 3, px + 2, py + 33, accent());
            rounded(g, px + 7, py + 8, 20, 20, PANEL);
            g.renderItem(new ItemStack(m.icon), px + 9, py + 10);
            String badge = m.bind.get() > 0 ? keyName(m.bind.get()) : "";
            int badgeW = badge.isEmpty() ? 0 : font.width(badge) + 6;
            String title = trim(m.name, cw - 66 - badgeW);
            text(g, title, px + 32, py + 8, TEXT);
            if (badgeW > 0) {
                int bx = px + 36 + font.width(title);
                rounded(g, bx, py + 6, badgeW, 12, LINE);
                text(g, badge, bx + 3, py + 8, DIM);
            }
            text(g, trim(m.description, cw - 64), px + 32, py + 21, DIM);
            // Registered before the toggle so the toggle, added later, wins the click.
            hit(px, py, cw, 36, button -> { go(() -> {}); selected = m; });
            toggle(g, px + cw - 28, py + 13, m);
        }
        return (list.size() + 1) / 2 * 42;
    }

    private static String keyName(int key) {
        return key <= 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    private int drawSettings(GuiGraphics g, int x, int y, int w, Module m) {
        int start = y;
        for (Setting<?> s : m.settings) {
            text(g, s.name, x + 4, y + 4, TEXT);
            int right = x + w - 4;
            if (s instanceof BoolSetting b) {
                rounded(g, right - 22, y + 3, 22, 11, b.get() ? accent() : LINE);
                rounded(g, b.get() ? right - 10 : right - 21, y + 4, 9, 9, 0xFFFFFFFF);
                hit(x, y, w, 18, btn -> b.set(!b.get()));
                y += 18;
            } else if (s instanceof NumberSetting n) {
                String v = n.step >= 1 ? String.valueOf(n.asInt()) : String.format(Locale.ROOT, "%.2f", n.get());
                int sw = w / 2, sx = right - sw;
                text(g, v, sx - font.width(v) - 6, y + 4, DIM);
                g.fill(sx, y + 7, right, y + 10, LINE);
                int fx = sx + (int) ((n.get() - n.min) / (n.max - n.min) * sw);
                g.fill(sx, y + 7, fx, y + 10, accent());
                rounded(g, fx - 3, y + 4, 6, 9, 0xFFFFFFFF);
                BiConsumer<Double, Double> set = (px, py) ->
                        n.set(n.min + Math.max(0, Math.min(1, (px - sx) / sw)) * (n.max - n.min));
                hitDrag(sx - 3, y, sw + 6, 18, set);
                y += 18;
            } else if (s instanceof ModeSetting mode) {
                String v = mode.get() + (openMode == mode ? "  ^" : "  v");
                text(g, v, right - font.width(v), y + 4, DIM);
                hit(x, y, w, 18, btn -> openMode = openMode == mode ? null : mode);
                y += 18;
                if (openMode == mode) {
                    for (String option : mode.options) {
                        text(g, option, right - font.width(option), y + 3, option.equals(mode.get()) ? accent() : TEXT);
                        hit(x, y, w, 14, btn -> { mode.set(option); openMode = null; });
                        y += 14;
                    }
                }
            } else if (s instanceof KeySetting key) {
                String v = listening == key ? "Press a key (Esc clears)" : keyName(key.get());
                text(g, v, right - font.width(v), y + 4, listening == key ? accent() : DIM);
                hit(x, y, w, 18, btn -> listening = key);
                y += 18;
            } else if (s instanceof ColorSetting color) {
                y += drawPicker(g, right - 100, y + 2, color);
            }
            g.fill(x, y, x + w, y + 1, 0x20FFFFFF);
            y += 2;
        }
        return y - start;
    }

    private void hitDrag(int x, int y, int w, int h, BiConsumer<Double, Double> action) {
        hit(x, y, w, h, btn -> {
            drag = action;
            action.accept(lastX, lastY);
        });
    }

    private double lastX, lastY;

    /** Saturation/value square above a hue strip. */
    private int drawPicker(GuiGraphics g, int x, int y, ColorSetting color) {
        float[] c = hsb.computeIfAbsent(color, k -> rgbToHsb(k.get()));
        if ((Color.HSBtoRGB(c[0], c[1], c[2]) & 0xFFFFFF) != color.get()) {
            c = rgbToHsb(color.get()); // changed by a config load
            hsb.put(color, c);
        }
        float[] v = c;
        for (int i = 0; i < 100; i++) {
            g.fillGradient(x + i, y, x + i + 1, y + 40, Color.HSBtoRGB(v[0], i / 99f, 1), 0xFF000000);
            g.fill(x + i, y + 43, x + i + 1, y + 51, Color.HSBtoRGB(i / 99f, 1, 1));
        }
        int px = x + (int) (v[1] * 99), py = y + (int) ((1 - v[2]) * 39), hx = x + (int) (v[0] * 99);
        g.fill(px - 2, py - 2, px + 2, py + 2, 0xFFFFFFFF);
        g.fill(px - 1, py - 1, px + 1, py + 1, 0xFF000000 | color.get());
        g.fill(hx - 1, y + 42, hx + 1, y + 52, 0xFFFFFFFF);
        g.fill(x - 18, y, x - 6, y + 12, 0xFF000000 | color.get());
        hitDrag(x, y, 100, 40, (mx, my) -> {
            v[1] = clamp((mx - x) / 99);
            v[2] = 1 - clamp((my - y) / 39);
            color.set(Color.HSBtoRGB(v[0], v[1], v[2]) & 0xFFFFFF);
        });
        hitDrag(x, y + 42, 100, 10, (mx, my) -> {
            v[0] = clamp((mx - x) / 99);
            color.set(Color.HSBtoRGB(v[0], v[1], v[2]) & 0xFFFFFF);
        });
        return 56;
    }

    private static float clamp(double d) { return (float) Math.max(0, Math.min(1, d)); }

    private static float[] rgbToHsb(int rgb) {
        return Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
    }

    private void drawConfigs(GuiGraphics g, int x, int y, int w) {
        text(g, "Type a name, then save. Click a profile to load it.", x, y, DIM);
        rounded(g, x, y + 14, 160, 18, CARD);
        text(g, configName + "_", x + 6, y + 19, TEXT);
        rounded(g, x + 166, y + 14, 46, 18, accent());
        text(g, "Save", x + 177, y + 19, 0xFFFFFFFF);
        hit(x + 166, y + 14, 46, 18, b -> { if (!configName.isEmpty()) ConfigManager.save(configName); });
        List<String> names = ConfigManager.list();
        scrollArea(g, x, y + 40, w, height - (height - Math.min(height - 16, 330)) / 2 - 6, () -> {
            int row = y + 40 - scroll;
            for (String name : names) {
                rounded(g, x, row, w, 18, CARD);
                text(g, name, x + 6, row + 5, TEXT);
                hit(x, row, w, 18, b -> { configName = name; ConfigManager.load(name); });
                row += 21;
            }
            return names.size() * 21;
        });
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (listening != null) {
            listening = null;
            return true;
        }
        lastX = event.x();
        lastY = event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.contains(lastX, lastY)) continue;
            hit.action.accept(event.button());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag == null) return false;
        drag.accept(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        drag = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (sy * 20)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (listening != null) {
            listening.set(key == GLFW.GLFW_KEY_ESCAPE ? -1 : key);
            listening = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && selected == null) {
            if (tab == 2 && !configName.isEmpty()) configName = configName.substring(0, configName.length() - 1);
            else if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (listening != null || selected != null) return false;
        String s = event.codepointAsString();
        if (tab == 2) {
            // Restricted set: the name becomes a file name.
            if (s.matches("[A-Za-z0-9_-]") && configName.length() < 24) configName += s;
        } else if (search.length() < 30) {
            search += s;
            scroll = 0;
        }
        return true;
    }
}
