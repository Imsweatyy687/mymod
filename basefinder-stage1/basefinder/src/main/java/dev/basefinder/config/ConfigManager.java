package dev.basefinder.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.basefinder.module.Module;
import dev.basefinder.module.ModuleManager;
import dev.basefinder.setting.Setting;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ConfigManager {
    public static final String DEFAULT = "default";
    private static final Logger LOG = LoggerFactory.getLogger("basefinder");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("basefinder");

    public static void save(String name) {
        JsonObject root = new JsonObject();
        for (Module m : ModuleManager.INSTANCE.all()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("enabled", m.isEnabled());
            for (Setting<?> s : m.settings) obj.add(s.name, s.toJson());
            root.add(m.name, obj);
        }
        try {
            Files.createDirectories(DIR);
            Path tmp = DIR.resolve(name + ".tmp");
            Files.writeString(tmp, GSON.toJson(root));
            Files.move(tmp, DIR.resolve(name + ".json"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save config {}", name, e);
        }
    }

    public static void load(String name) {
        Path file = DIR.resolve(name + ".json");
        if (!Files.exists(file)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Module m : ModuleManager.INSTANCE.all()) {
                if (!root.has(m.name)) continue;
                JsonObject obj = root.getAsJsonObject(m.name);
                for (Setting<?> s : m.settings) if (obj.has(s.name)) s.fromJson(obj.get(s.name));
                if (obj.has("enabled")) m.setEnabled(obj.get("enabled").getAsBoolean());
            }
        } catch (Exception e) {
            LOG.error("Could not load config {}", name, e);
        }
    }

    public static List<String> list() {
        try (Stream<Path> files = Files.list(DIR)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
