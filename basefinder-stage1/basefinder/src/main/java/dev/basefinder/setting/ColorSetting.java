package dev.basefinder.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Opaque RGB colour (0xRRGGBB). Opacity is a separate NumberSetting where needed. */
public class ColorSetting extends Setting<Integer> {
    public ColorSetting(String name, int rgb) { super(name, rgb); }
    public int argb(double alpha) { return ((int) Math.round(alpha * 255) << 24) | (value & 0xFFFFFF); }
    public JsonElement toJson() { return new JsonPrimitive(value); }
    public void fromJson(JsonElement j) { value = j.getAsInt() & 0xFFFFFF; }
}
