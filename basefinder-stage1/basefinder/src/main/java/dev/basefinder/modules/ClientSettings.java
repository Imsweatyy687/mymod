package dev.basefinder.modules;

import dev.basefinder.module.Category;
import dev.basefinder.module.Module;
import dev.basefinder.setting.ColorSetting;
import net.minecraft.world.item.Items;

public class ClientSettings extends Module {
    public static ColorSetting accent;

    public ClientSettings() {
        super("Appearance", "ClickGUI and HUD accent colour.", Category.CLIENT, Items.PAINTING);
        accent = add(new ColorSetting("Accent", 0x7C5CFF));
    }
}
