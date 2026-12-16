package dev.basefinder.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class BoolSetting extends Setting<Boolean> {
    public BoolSetting(String name, boolean value) { super(name, value); }
    public JsonElement toJson() { return new JsonPrimitive(value); }
    public void fromJson(JsonElement j) { value = j.getAsBoolean(); }
}
