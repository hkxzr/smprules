package me.hkxzr.smprules.command;

import me.hkxzr.smprules.dimensions.DimensionGate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /dimension — open or close the Nether and End (works from the console).
 *
 *   /dimension status
 *   /dimension open  <nether|end>
 *   /dimension close <nether|end>
 *
 * "lock"/"unlock" are accepted as aliases for close/open.
 */
public final class DimensionCommand implements CommandExecutor, TabCompleter {

    private static final List<String> ACTIONS = List.of("open", "close", "status");
    private static final List<String> DIMS = List.of("nether", "end");

    private final DimensionGate gate;

    public DimensionCommand(DimensionGate gate) {
        this.gate = gate;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            status(sender);
            return true;
        }

        boolean open;
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "open", "unlock" -> open = true;
            case "close", "lock" -> open = false;
            default -> {
                err(sender, "Usage: /" + label + " <open|close|status> [nether|end]");
                return true;
            }
        }

        if (args.length < 2) {
            err(sender, "Which dimension? /" + label + " " + args[0].toLowerCase(Locale.ROOT) + " <nether|end>");
            return true;
        }
        World.Environment env = parseDimension(args[1]);
        if (env == null) {
            err(sender, "Unknown dimension '" + args[1] + "'. Use nether or end.");
            return true;
        }

        if (gate.isOpen(env) == open) {
            info(sender, "The " + DimensionGate.label(env) + " is already " + (open ? "open" : "closed") + ".");
            return true;
        }

        gate.setOpen(env, open);
        ok(sender, "The " + DimensionGate.label(env) + " is now " + (open ? "OPEN" : "CLOSED") + ".");
        Bukkit.broadcast(Component.text(
                "The " + DimensionGate.label(env) + " is now " + (open ? "OPEN!" : "CLOSED."),
                open ? NamedTextColor.GREEN : NamedTextColor.RED));
        return true;
    }

    private void status(CommandSender sender) {
        sender.sendMessage(Component.text("Dimension status:", NamedTextColor.GOLD));
        for (World.Environment env : List.of(World.Environment.NETHER, World.Environment.THE_END)) {
            boolean open = gate.isOpen(env);
            sender.sendMessage(Component.text("  " + DimensionGate.label(env) + ": " + (open ? "OPEN" : "CLOSED"),
                    open ? NamedTextColor.GREEN : NamedTextColor.RED));
        }
    }

    private World.Environment parseDimension(String arg) {
        return switch (arg.toLowerCase(Locale.ROOT)) {
            case "nether", "the_nether" -> World.Environment.NETHER;
            case "end", "the_end" -> World.Environment.THE_END;
            default -> null;
        };
    }

    private void ok(CommandSender sender, String msg) {
        sender.sendMessage(Component.text(msg, NamedTextColor.GREEN));
    }

    private void info(CommandSender sender, String msg) {
        sender.sendMessage(Component.text(msg, NamedTextColor.YELLOW));
    }

    private void err(CommandSender sender, String msg) {
        sender.sendMessage(Component.text(msg, NamedTextColor.RED));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(ACTIONS, args[0]);
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("status")) {
            return filter(DIMS, args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(p)) {
                out.add(option);
            }
        }
        return out;
    }
}
