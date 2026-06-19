package me.hkxzr.smprules.command;

import me.hkxzr.smprules.SmpRulesPlugin;
import me.hkxzr.smprules.items.ItemRules;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /smprules — manage item limitations from the console (or any op).
 *
 *   /smprules list
 *   /smprules info  <item>
 *   /smprules ban   <item>
 *   /smprules limit <item> <count>
 *   /smprules allow <item>
 *   /smprules reset <item>            (zero a LIMIT item's server-wide counter)
 *   /smprules reload
 *
 * <item> accepts names like "mace", "end_crystal", or "minecraft:respawn_anchor".
 */
public final class SmpRulesCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS =
            List.of("list", "info", "ban", "limit", "allow", "reset", "reload", "help");

    private final SmpRulesPlugin plugin;
    private final ItemRules rules;

    public SmpRulesCommand(SmpRulesPlugin plugin, ItemRules rules) {
        this.plugin = plugin;
        this.rules = rules;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender, label);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadRules();
                ok(sender, "Reloaded config.yml and items.yml.");
            }
            case "list" -> doList(sender);
            case "info" -> {
                Material material = requireMaterial(sender, args, 1);
                if (material != null) {
                    doInfo(sender, material);
                }
            }
            case "ban" -> {
                Material material = requireMaterial(sender, args, 1);
                if (material != null) {
                    rules.ban(material);
                    ok(sender, ItemRules.displayName(material) + " is now BANNED (no craft, place, or use).");
                }
            }
            case "limit" -> {
                Material material = requireMaterial(sender, args, 1);
                if (material == null) {
                    return true;
                }
                if (args.length < 3) {
                    err(sender, "Usage: /" + label + " limit <item> <count>");
                    return true;
                }
                Integer count = parseCount(sender, args[2]);
                if (count == null) {
                    return true;
                }
                rules.limit(material, count);
                ok(sender, ItemRules.displayName(material) + " is now LIMITED to " + count
                        + " server-wide (crafted so far: " + rules.getCraftedCount(material) + ").");
            }
            case "allow" -> {
                Material material = requireMaterial(sender, args, 1);
                if (material != null) {
                    rules.allow(material);
                    ok(sender, ItemRules.displayName(material) + " has no limitation now.");
                }
            }
            case "reset" -> {
                Material material = requireMaterial(sender, args, 1);
                if (material != null) {
                    rules.setCraftedCount(material, 0);
                    ok(sender, "Reset the crafted counter for " + ItemRules.displayName(material) + " to 0.");
                }
            }
            default -> {
                err(sender, "Unknown subcommand '" + args[0] + "'.");
                sendHelp(sender, label);
            }
        }
        return true;
    }

    private void doList(CommandSender sender) {
        Map<Material, ItemRules.Rule> all = rules.all();
        if (all.isEmpty()) {
            info(sender, "No item limitations are set.");
            return;
        }
        info(sender, "Item limitations (" + all.size() + "):");
        all.forEach((material, rule) -> {
            String line = rule.mode() == ItemRules.Mode.BAN
                    ? " - " + ItemRules.displayName(material) + ": BANNED"
                    : " - " + ItemRules.displayName(material) + ": LIMIT "
                            + rules.getCraftedCount(material) + "/" + rule.limit() + " crafted";
            sender.sendMessage(Component.text(line, NamedTextColor.GRAY));
        });
    }

    private void doInfo(CommandSender sender, Material material) {
        ItemRules.Rule rule = rules.getRule(material);
        if (rule == null) {
            info(sender, ItemRules.displayName(material) + ": no limitation.");
        } else if (rule.mode() == ItemRules.Mode.BAN) {
            info(sender, ItemRules.displayName(material) + ": BANNED (can't be crafted, placed, or used).");
        } else {
            info(sender, ItemRules.displayName(material) + ": LIMITED to " + rule.limit()
                    + " server-wide. Crafted so far: " + rules.getCraftedCount(material) + ".");
        }
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private Material requireMaterial(CommandSender sender, String[] args, int index) {
        if (args.length <= index) {
            err(sender, "You must name an item, e.g. mace or end_crystal.");
            return null;
        }
        Material material = ItemRules.parseMaterial(args[index]);
        if (material == null) {
            err(sender, "Unknown item: '" + args[index] + "'.");
        }
        return material;
    }

    private Integer parseCount(CommandSender sender, String raw) {
        try {
            int n = Integer.parseInt(raw);
            if (n < 0) {
                throw new NumberFormatException();
            }
            return n;
        } catch (NumberFormatException ex) {
            err(sender, "Count must be a whole number 0 or greater.");
            return null;
        }
    }

    private void sendHelp(CommandSender sender, String label) {
        sender.sendMessage(Component.text("SmpRules item limitations:", NamedTextColor.GOLD));
        String[] lines = {
                "/" + label + " list                 - show every limitation",
                "/" + label + " info  <item>          - show one item's rule",
                "/" + label + " ban   <item>          - block crafting, placing, and use",
                "/" + label + " limit <item> <count>  - allow only <count> crafted server-wide",
                "/" + label + " allow <item>          - remove any limitation",
                "/" + label + " reset <item>          - zero a limited item's counter",
                "/" + label + " reload                - reload config.yml and items.yml",
        };
        for (String line : lines) {
            sender.sendMessage(Component.text("  " + line, NamedTextColor.GRAY));
        }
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

    // ── tab completion ─────────────────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("info") || sub.equals("ban") || sub.equals("limit")
                    || sub.equals("allow") || sub.equals("reset")) {
                return materialSuggestions(args[1]);
            }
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

    private List<String> materialSuggestions(String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Material material : Material.values()) {
            if (!material.isItem() && !material.isBlock()) {
                continue;
            }
            String name = material.name().toLowerCase(Locale.ROOT);
            if (name.startsWith(p)) {
                out.add(name);
                if (out.size() >= 50) {
                    break;
                }
            }
        }
        return out;
    }
}
