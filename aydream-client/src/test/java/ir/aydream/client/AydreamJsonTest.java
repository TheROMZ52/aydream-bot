package ir.aydream.client;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AydreamJsonTest {
    @Test
    void parsesFullStatus() {
        String json = "{\"health\":20,\"food\":18,\"task\":\"idle\",\"busy\":false,\"lastActivity\":\"mining\","
            + "\"position\":{\"x\":1,\"y\":64,\"z\":-3},"
            + "\"players\":[{\"name\":\"Steve\",\"distance\":4.5},{\"name\":\"Alex\"}],"
            + "\"homes\":{\"base\":{},\"farm\":{}}}";
        AydreamJson.StatusSnapshot s = AydreamJson.parseStatus(json);
        assertEquals("20", s.health());
        assertEquals("18", s.food());
        assertEquals("idle", s.task());
        assertEquals("false", s.busy());
        assertEquals("mining", s.lastActivity());
        assertEquals("1 64 -3", s.position());
        assertEquals(List.of("Steve  4.5m", "Alex"), s.players());
        assertEquals(List.of("base", "farm"), s.homes());
    }

    @Test
    void statusSurvivesGarbage() {
        for (String bad : new String[] {null, "", "not json", "[]", "{\"players\":5,\"homes\":[]}"}) {
            AydreamJson.StatusSnapshot s = AydreamJson.parseStatus(bad);
            assertEquals("--", s.health());
            assertEquals("--", s.position());
            assertTrue(s.players().isEmpty());
            assertTrue(s.homes().isEmpty());
        }
    }

    @Test
    void parsesInventory() {
        String json = "{\"items\":[{\"name\":\"dirt\",\"count\":12},{\"name\":\"torch\",\"count\":3}],\"held\":{\"name\":\"torch\"}}";
        AydreamJson.InventorySnapshot s = AydreamJson.parseInventory(json);
        assertEquals(List.of("dirt x12", "torch x3"), s.items());
        assertEquals("torch", s.heldItem());
    }

    @Test
    void emptyInventoryHoldsNothing() {
        AydreamJson.InventorySnapshot s = AydreamJson.parseInventory("{}");
        assertTrue(s.items().isEmpty());
        assertEquals("empty", s.heldItem());
    }

    @Test
    void commandBodyEscapesAndRoundTrips() {
        String command = "!say \"hi\" \\ back";
        String body = AydreamJson.commandBody(command);
        assertEquals(command, JsonParser.parseString(body).getAsJsonObject().get("command").getAsString());
    }

    @Test
    void dispatchBodyCarriesRef() {
        assertEquals("main", JsonParser.parseString(AydreamJson.dispatchBody("main")).getAsJsonObject().get("ref").getAsString());
    }

    @Test
    void readsStringArrayAndIgnoresOtherTypes() {
        assertEquals(List.of("a", "b"), AydreamJson.stringArray("{\"messages\":[\"a\",1,\"b\",null]}", "messages"));
        assertTrue(AydreamJson.stringArray("{\"messages\":\"x\"}", "messages").isEmpty());
    }

    @Test
    void readsFirstWorkflowRun() {
        String json = "{\"workflow_runs\":[{\"id\":42,\"status\":\"completed\",\"conclusion\":\"success\"},{\"id\":1}]}";
        assertEquals("42", AydreamJson.firstArrayObjectNumber(json, "workflow_runs", "id"));
        assertEquals("completed", AydreamJson.firstArrayObjectValue(json, "workflow_runs", "status"));
        assertEquals("", AydreamJson.firstArrayObjectValue("{\"workflow_runs\":[]}", "workflow_runs", "status"));
    }
}
