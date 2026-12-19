package ir.aydream.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class AydreamClient implements ClientModInitializer {
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final AydreamApiClient api = new AydreamApiClient(httpClient);
    private final AydreamApiService service =
        new AydreamApiService(httpClient, task -> MinecraftClient.getInstance().execute(task));

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> register(dispatcher));
    }

    private void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
            literal("dream")
                .executes(context -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    // IMPORTANT: client.send() queues the task for the NEXT tick.
                    // client.execute() runs immediately when already on the render thread,
                    // and then the chat screen closes itself and wipes our screen
                    // (that was why /dream showed nothing, with no error).
                    client.send(() -> client.setScreen(new AydreamScreen(null)));
                    return 1;
                })
                .then(literal("help").executes(context -> {
                    sendHelp(context.getSource());
                    return 1;
                }))
                .then(argument("command", StringArgumentType.greedyString()).executes(context -> {
                    String command = StringArgumentType.getString(context, "command").trim();
                    if (command.isEmpty()) {
                        sendHelp(context.getSource());
                        return 1;
                    }
                    sendCommand(context.getSource(), command);
                    return 1;
                }))
        );
    }

    private void sendCommand(FabricClientCommandSource source, String command) {
        AydreamConfig config = AydreamConfig.load(MinecraftClient.getInstance().runDirectory.toPath());
        if (config.apiToken().isBlank()) {
            source.sendFeedback(Text.literal("Aydream API token is not configured. Open /dream and set it in Settings."));
            return;
        }

        String botCommand = command.startsWith("!") ? command : "!" + command;
        HttpRequest request = api.buildRequest(
            config.apiUrl(), config.apiToken(), "/api/action", "POST", AydreamJson.commandBody(botCommand));
        if (request == null) {
            source.sendFeedback(Text.literal("Aydream API URL is invalid."));
            return;
        }

        service.send(null, request, result -> {
            if (result.ok()) {
                source.sendFeedback(Text.literal("Aydream: " + botCommand));
            } else if (result.kind() == AydreamApiResult.Kind.OFFLINE) {
                source.sendFeedback(Text.literal("Aydream API offline."));
            } else {
                source.sendFeedback(Text.literal("Aydream command failed: " + result.describe()));
            }
        });
    }

    private void sendHelp(FabricClientCommandSource source) {
        source.sendFeedback(Text.literal("Use /dream <command> to control AyDream. Example: /dream follow TheROMZ53"));
        source.sendFeedback(Text.literal("Commands: trust, untrust, trusted, deposit, profile, pos, stripmine, patrol, farmgroup, goto, look, wander, eat, inventory, mine, farm, collect, trade, give, kill, skin, dig, place, guard, uptime, report, stats, waypoint, status, login, register, cmd, reconnect, coords, time, lookat, follow, come, scan, block, find, totem, weapon, tool, attack, stop, players, near, health, sethome, home, delhome, equip, armor, drop, hand, jump, sprint, sneak, move, face, distance, where, watch, autopilot, clear, say, sik"));
    }
}
