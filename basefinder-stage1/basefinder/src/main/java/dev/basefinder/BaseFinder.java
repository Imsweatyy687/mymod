package dev.basefinder;

import com.mojang.blaze3d.platform.InputConstants;
import dev.basefinder.config.ConfigManager;
import dev.basefinder.gui.ClickGuiScreen;
import dev.basefinder.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class BaseFinder implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModuleManager modules = ModuleManager.INSTANCE;
        modules.init();
        ConfigManager.load(ConfigManager.DEFAULT);

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("basefinder", "main"));
        KeyMapping openGui = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.basefinder.gui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openGui.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new ClickGuiScreen());
            }
            if (mc.level == null || mc.player == null) return;
            modules.tick(mc);
            // Gizmos submitted here stay on screen until the next tick.
            try (Gizmos.TemporaryCollection ignored = mc.collectPerTickGizmos()) {
                modules.renderWorld(mc);
            }
        });
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> modules.all().forEach(m -> m.onChunkLoad(chunk.getPos())));
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> modules.all().forEach(m -> m.onChunkUnload(chunk.getPos())));
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ConfigManager.save(ConfigManager.DEFAULT));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("basefinder", "hud"),
                (graphics, delta) -> modules.renderHud(graphics));
    }
}
