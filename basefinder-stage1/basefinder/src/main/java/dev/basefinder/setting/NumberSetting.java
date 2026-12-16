package dev.basefinder.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class NumberSetting extends Setting<Double> {
    public final double min, max, step;

    public NumberSetting(String name, double value, double min, double max, double step) {
        super(name, value);
        this.min = min;
        this.max = max;
        this.step = step;
    }

    @Override
    public void set(Double v) {
        value = Math.max(min, Math.min(max, Math.round(v / step) * step));
    }

    public int asInt() { return (int) Math.round(value); }
    public JsonElement toJson() { return new JsonPrimitive(value); }
    public void fromJson(JsonElement j) { set(j.getAsDouble()); }
}
