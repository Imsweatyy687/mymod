package dev.basefinder.module;

import dev.basefinder.setting.KeySetting;
import dev.basefinder.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;

public abstract class Module {
    public final String name, description;
    public final Category category;
    public final Item icon;
    public final List<Setting<?>> settings = new ArrayList<>();
    public final KeySetting bind = add(new KeySetting("Keybind", -1));
    private boolean enabled;

    protected Module(String name, String description, Category category, Item icon) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.icon = icon;
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
    }

    protected void onEnable() {}
    protected void onDisable() {}
    public void onTick(Minecraft mc) {}
    public void onRenderWorld(Minecraft mc) {}
    public void onRenderHud(Minecraft mc, GuiGraphics g) {}
    public void onChunkLoad(ChunkPos pos) {}
    public void onChunkUnload(ChunkPos pos) {}
}
