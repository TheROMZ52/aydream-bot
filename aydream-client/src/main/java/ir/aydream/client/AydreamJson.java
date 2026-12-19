package ir.aydream.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Typed, defensive JSON decoding for the local Aydream API and GitHub responses. */
public final class AydreamJson {
    private AydreamJson() {}

    public record StatusSnapshot(
        String health,
        String food,
        String task,
        String busy,
        String lastActivity,
        String position,
        List<String> players,
        List<String> homes
    ) {}

    public record InventorySnapshot(List<String> items, String heldItem) {}

    /** Body for POST /api/action. */
    public static String commandBody(String command) {
        JsonObject body = new JsonObject();
        body.addProperty("command", command);
        return body.toString();
    }

    /** Body for a GitHub workflow_dispatch request. */
    public static String dispatchBody(String ref) {
        JsonObject body = new JsonObject();
        body.addProperty("ref", ref);
        return body.toString();
    }

    public static StatusSnapshot parseStatus(String json) {
        JsonObject root = object(json);
        JsonObject position = childObject(root, "position");
        String x = primitive(position, "x");
        String y = primitive(position, "y");
        String z = primitive(position, "z");
        String coordinates = isMissing(x) || isMissing(y) || isMissing(z) ? "--" : x + " " + y + " " + z;

        List<String> players = new ArrayList<>();
        JsonElement playerElement = root.get("players");
        if (playerElement != null && playerElement.isJsonArray()) {
            for (JsonElement element : playerElement.getAsJsonArray()) {
                if (!element.isJsonObject()) continue;
                JsonObject player = element.getAsJsonObject();
                String name = primitive(player, "name");
                if (isMissing(name)) continue;
                String distance = primitive(player, "distance");
                players.add(isMissing(distance) ? name : name + "  " + distance + "m");
            }
        }

        List<String> homes = new ArrayList<>();
        JsonObject homeObject = childObject(root, "homes");
        for (Map.Entry<String, JsonElement> entry : homeObject.entrySet()) {
            homes.add(entry.getKey());
        }

        return new StatusSnapshot(
            primitive(root, "health"),
            primitive(root, "food"),
            primitive(root, "task"),
            primitive(root, "busy"),
            primitive(root, "lastActivity"),
            coordinates,
            List.copyOf(players),
            List.copyOf(homes)
        );
    }

    public static InventorySnapshot parseInventory(String json) {
        JsonObject root = object(json);
        List<String> items = new ArrayList<>();
        JsonElement itemElement = root.get("items");
        if (itemElement != null && itemElement.isJsonArray()) {
            for (JsonElement element : itemElement.getAsJsonArray()) {
                if (!element.isJsonObject()) continue;
                JsonObject item = element.getAsJsonObject();
                String name = primitive(item, "name");
                if (!isMissing(name)) items.add(name + " x" + primitive(item, "count"));
            }
        }
        JsonObject held = childObject(root, "held");
        String heldName = primitive(held, "name");
        return new InventorySnapshot(List.copyOf(items), isMissing(heldName) ? "empty" : heldName);
    }

    public static List<String> stringArray(String json, String key) {
        JsonObject root = object(json);
        List<String> values = new ArrayList<>();
        JsonElement element = root.get(key);
        if (element != null && element.isJsonArray()) {
            for (JsonElement value : element.getAsJsonArray()) {
                if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    values.add(value.getAsString());
                }
            }
        }
        return values;
    }

    public static String firstArrayObjectValue(String json, String arrayKey, String key) {
        JsonArray array = array(object(json), arrayKey);
        if (array.size() == 0 || !array.get(0).isJsonObject()) return "";
        String value = primitive(array.get(0).getAsJsonObject(), key);
        return "--".equals(value) ? "" : value;
    }

    public static String firstArrayObjectNumber(String json, String arrayKey, String key) {
        JsonArray array = array(object(json), arrayKey);
        if (array.size() == 0 || !array.get(0).isJsonObject()) return "";
        JsonElement element = array.get(0).getAsJsonObject().get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()
            ? element.getAsString() : "";
    }

    private static JsonArray array(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : new JsonArray();
    }

    public static String value(String json, String key) {
        return primitive(object(json), key);
    }

    public static String number(String json, String key) {
        JsonElement element = object(json).get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()
            ? element.getAsString() : "";
    }

    private static JsonObject object(String json) {
        try {
            JsonElement parsed = JsonParser.parseString(json == null ? "" : json);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        } catch (RuntimeException ignored) {
            return new JsonObject();
        }
    }

    private static JsonObject childObject(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    private static String primitive(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull() || !element.isJsonPrimitive()) return "--";
        return element.getAsString();
    }

    private static boolean isMissing(String value) {
        return value == null || value.isBlank() || "--".equals(value) || "null".equals(value);
    }
}
