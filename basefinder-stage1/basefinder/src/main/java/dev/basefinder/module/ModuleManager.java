package dev.basefinder.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.basefinder.modules.ClientSettings;
import dev.basefinder.modules.ModuleList;
import dev.basefinder.modules.SusChunks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class ModuleManager {
    public static final ModuleManager INSTANCE = new ModuleManager();
    private final List<Module> modules = new ArrayList<>();
    private final Set<Module> held = new HashSet<>();

    /** Register new modules here. */
    public void init() {
        modules.add(new SusChunks());
        modules.add(new ModuleList());
        modules.add(new ClientSettings());
    }

    public List<Module> all() { return modules; }

    public List<Module> in(Category category) {
        return modules.stream().filter(m -> m.category == category).toList();
    }

    public void tick(Minecraft mc) {
        for (Module m : modules) {
            int key = m.bind.get();
            boolean down = key > 0 && mc.screen == null && InputConstants.isKeyDown(mc.getWindow(), key);
            if (!down) held.remove(m);
            else if (held.add(m)) m.setEnabled(!m.isEnabled());
            if (m.isEnabled()) m.onTick(mc);
        }
    }

    public void renderWorld(Minecraft mc) {
        for (Module m : modules) if (m.isEnabled()) m.onRenderWorld(mc);
    }

    public void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        for (Module m : modules) if (m.isEnabled()) m.onRenderHud(mc, g);
    }
}
