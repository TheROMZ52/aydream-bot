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
        List<String> homes,
        String connectionState,
        String connectionReason,
        int retryIn
    ) {}

    public record LogSnapshot(long last, List<String> lines) {}

    public record SettingsSnapshot(
        String host, String port, String username, String version,
        String controller, String redirectCommand, boolean hasPassword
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

        JsonObject connection = childObject(root, "connection");
        String stateValue = primitive(connection, "state");
        String reasonValue = primitive(connection, "reason");
        int retryIn = 0;
        try {
            retryIn = Integer.parseInt(primitive(connection, "retryIn"));
        } catch (NumberFormatException ignored) {
            // no retry pending
        }
        String connectionState = isMissing(stateValue) ? "unknown" : stateValue;
        String connectionReason = isMissing(reasonValue) ? "" : reasonValue;

        return new StatusSnapshot(
            primitive(root, "health"),
            primitive(root, "food"),
            primitive(root, "task"),
            primitive(root, "busy"),
            primitive(root, "lastActivity"),
            coordinates,
            List.copyOf(players),
            List.copyOf(homes),
            connectionState,
            connectionReason,
            retryIn
        );
    }

    public static LogSnapshot parseLogs(String json) {
        JsonObject root = object(json);
        long last = 0L;
        try {
            last = Long.parseLong(primitive(root, "last"));
        } catch (NumberFormatException ignored) {
            // keep 0
        }
        List<String> lines = new ArrayList<>();
        for (JsonElement element : array(root, "lines")) {
            if (!element.isJsonObject()) continue;
            String text = primitive(element.getAsJsonObject(), "text");
            if (!isMissing(text)) lines.add(text);
        }
        return new LogSnapshot(last, List.copyOf(lines));
    }

    public static SettingsSnapshot parseSettings(String json) {
        JsonObject root = object(json);
        JsonElement has = root.get("hasPassword");
        return new SettingsSnapshot(
            blankIfMissing(primitive(root, "host")),
            blankIfMissing(primitive(root, "port")),
            blankIfMissing(primitive(root, "username")),
            blankIfMissing(primitive(root, "version")),
            blankIfMissing(primitive(root, "controller")),
            blankIfMissing(primitive(root, "redirectCommand")),
            has != null && has.isJsonPrimitive() && has.getAsBoolean()
        );
    }

    /** Body for POST /api/settings; an empty password means "keep the current one". */
    public static String settingsBody(String host, String port, String username, String version,
                                      String controller, String redirectCommand, String password, boolean reconnect) {
        JsonObject body = new JsonObject();
        body.addProperty("host", host.trim());
        try {
            body.addProperty("port", Integer.parseInt(port.trim()));
        } catch (NumberFormatException error) {
            body.addProperty("port", port.trim());
        }
        body.addProperty("username", username.trim());
        body.addProperty("version", version.trim());
        body.addProperty("controller", controller.trim());
        body.addProperty("redirectCommand", redirectCommand.trim());
        if (password != null && !password.isEmpty()) body.addProperty("password", password);
        if (reconnect) body.addProperty("reconnect", true);
        return body.toString();
    }

    /** The "error" field of an API error response, or an empty string. */
    public static String errorMessage(String json) {
        String value = primitive(object(json), "error");
        return isMissing(value) ? "" : value;
    }

    private static String blankIfMissing(String value) {
        return isMissing(value) ? "" : value;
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
