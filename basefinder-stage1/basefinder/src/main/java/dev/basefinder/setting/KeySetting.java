package dev.basefinder.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** GLFW key code, or -1 for unbound. */
public class KeySetting extends Setting<Integer> {
    public KeySetting(String name, int key) { super(name, key); }
    public JsonElement toJson() { return new JsonPrimitive(value); }
    public void fromJson(JsonElement j) { value = j.getAsInt(); }
}
