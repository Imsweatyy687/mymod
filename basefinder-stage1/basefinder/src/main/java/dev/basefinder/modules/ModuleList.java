package dev.basefinder.modules;

import dev.basefinder.module.Category;
import dev.basefinder.module.Module;
import dev.basefinder.module.ModuleManager;
import dev.basefinder.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Items;

public class ModuleList extends Module {
    private final ModeSetting side = add(new ModeSetting("Side", "Right", "Left", "Right"));

    public ModuleList() {
        super("Module List", "Lists enabled modules on screen.", Category.HUD, Items.OAK_SIGN);
    }

    @Override
    public void onRenderHud(Minecraft mc, GuiGraphics g) {
        int y = 4;
        for (Module m : ModuleManager.INSTANCE.all()) {
            if (!m.isEnabled() || m.category == Category.HUD) continue;
            int w = mc.font.width(m.name);
            int x = side.get().equals("Left") ? 4 : g.guiWidth() - w - 4;
            g.fill(x - 2, y - 1, x + w + 2, y + 9, 0x90101016);
            g.drawString(mc.font, m.name, x, y, ClientSettings.accent.argb(1), true);
            y += 11;
        }
    }
}
