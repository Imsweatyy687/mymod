package dev.basefinder.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public class ModeSetting extends Setting<String> {
    public final List<String> options;

    public ModeSetting(String name, String value, String... options) {
        super(name, value);
        this.options = List.of(options);
    }

    public JsonElement toJson() { return new JsonPrimitive(value); }
    public void fromJson(JsonElement j) { if (options.contains(j.getAsString())) value = j.getAsString(); }
}
