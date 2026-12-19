package ir.aydream.client;

import java.util.List;

/** Button catalog for the simple command pages. */
public final class AydreamCommands {
    private AydreamCommands() {}

    public record Entry(String label, String command) {}

    public static List<Entry> forCategory(String category) {
        return switch (category) {
            case "movement" -> List.of(
                e("Follow", "!follow"),
                e("Come", "!come"),
                e("Wander", "!wander"),
                e("Autopilot On", "!autopilot on"),
                e("Autopilot Off", "!autopilot off"),
                e("Sprint On", "!sprint on"),
                e("Sprint Off", "!sprint off"),
                e("Sneak On", "!sneak on"),
                e("Sneak Off", "!sneak off"),
                e("Jump", "!jump 2"),
                e("Stop", "!stop")
            );
            case "combat" -> List.of(
                e("Weapon", "!weapon"),
                e("Totem", "!totem"),
                e("Attack", "!attack"),
                e("Status", "!status"),
                e("Stop Combat", "!stop")
            );
            case "homes" -> List.of(
                e("Home", "!home"),
                e("Set Home", "!sethome"),
                e("Delete Home", "!delhome"),
                e("Where", "!coords")
            );
            case "automation" -> List.of(
                e("Auto Eat", "!eat"),
                e("Autopilot On", "!autopilot on"),
                e("Autopilot Off", "!autopilot off"),
                e("Clear Tasks", "!clear"),
                e("Stop", "!stop")
            );
            case "inventory" -> List.of(
                e("Inventory", "!inv"),
                e("Armor", "!armor"),
                e("Best Weapon", "!weapon"),
                e("Best Tool", "!tool"),
                e("Eat", "!eat"),
                e("Hand", "!hand"),
                e("Clear", "!clear")
            );
            case "info" -> List.of(
                e("Players", "!players"),
                e("Health", "!health"),
                e("Near", "!near 10"),
                e("Status", "!status"),
                e("Position", "!coords"),
                e("Time", "!time"),
                e("Look", "!look"),
                e("Scan", "!scan 16")
            );
            default -> List.of();
        };
    }

    private static Entry e(String label, String command) {
        return new Entry(label, command);
    }
}
