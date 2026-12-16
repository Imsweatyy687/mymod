package dev.basefinder.module;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum Category {
    BASE_FINDING("Base Finding", Items.SPYGLASS),
    VISUALS("Visuals", Items.ENDER_EYE),
    HUD("HUD", Items.PAINTING),
    CLIENT("Settings", Items.COMPARATOR);

    public final String title;
    public final Item icon;

    Category(String title, Item icon) {
        this.title = title;
        this.icon = icon;
    }
}
