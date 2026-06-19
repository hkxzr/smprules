package me.hkxzr.smprules.items;

import me.hkxzr.smprules.SmpRulesPlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Central registry of item limitations. Backed by its own file, items.yml, so
 * that saving from a command never clobbers the comments in config.yml.
 *
 * Two kinds of rule:
 *   BAN        - the item can't be crafted, placed, or used.
 *   LIMIT <n>  - only <n> of the item may be crafted across the whole server.
 *
 * For LIMIT rules a server-wide "crafted" counter is stored next to the rule in
 * items.yml, so it survives restarts and is shared across every dimension.
 *
 * Everything here is mutable at runtime from /smprules and is saved immediately.
 */
public final class ItemRules {

    public enum Mode { BAN, LIMIT }

    /** A single rule. {@code limit} is only meaningful when mode is LIMIT. */
    public record Rule(Mode mode, int limit) {
        public static Rule ban() {
            return new Rule(Mode.BAN, 0);
        }

        public static Rule limit(int n) {
            return new Rule(Mode.LIMIT, Math.max(0, n));
        }
    }

    private final SmpRulesPlugin plugin;
    private final Map<Material, Rule> rules = new EnumMap<>(Material.class);

    private File file;
    private YamlConfiguration data;

    public ItemRules(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    // ── Loading / saving ─────────────────────────────────────────────────────

    /** (Re)loads every rule from items.yml, creating it with defaults if absent. */
    public void load() {
        rules.clear();
        file = new File(plugin.getDataFolder(), "items.yml");
        if (!file.exists()) {
            writeDefaults();
        }
        data = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection section = data.getConfigurationSection("item-rules");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            Material material = parseMaterial(key);
            if (material == null) {
                plugin.getLogger().warning("Unknown item in items.yml: " + key + " (skipped)");
                continue;
            }
            String modeName = section.getString(key + ".mode", "BAN");
            Mode mode;
            try {
                mode = Mode.valueOf(modeName.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Unknown mode '" + modeName + "' for " + key + " (skipped)");
                continue;
            }
            rules.put(material, mode == Mode.LIMIT
                    ? Rule.limit(section.getInt(key + ".limit", 1))
                    : Rule.ban());
        }
    }

    private void writeDefaults() {
        YamlConfiguration def = new YamlConfiguration();
        def.options().setHeader(List.of(
                "SmpRules item limitations.",
                "Manage these live with /smprules (works from the console too):",
                "  /smprules ban <item>            -> no craft, place, or use",
                "  /smprules limit <item> <count>  -> only <count> crafted server-wide",
                "  /smprules allow <item>          -> remove the limitation",
                "  /smprules list | info <item> | reset <item> | reload",
                "Changes made through those commands are saved back here automatically."));
        def.set("item-rules.MACE.mode", "LIMIT");
        def.set("item-rules.MACE.limit", 1);
        def.set("item-rules.END_CRYSTAL.mode", "BAN");
        def.set("item-rules.RESPAWN_ANCHOR.mode", "BAN");
        try {
            plugin.getDataFolder().mkdirs();
            def.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not write items.yml: " + ex.getMessage());
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save items.yml: " + ex.getMessage());
        }
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    /** The rule for this material, or null if there's no limitation. */
    public Rule getRule(Material material) {
        return rules.get(material);
    }

    /** A copy of every rule, for listing. */
    public Map<Material, Rule> all() {
        return new EnumMap<>(rules);
    }

    // ── Mutators (used by the command) ─────────────────────────────────────────

    public void ban(Material material) {
        rules.put(material, Rule.ban());
        persist(material);
    }

    public void limit(Material material, int count) {
        rules.put(material, Rule.limit(count));
        persist(material);
    }

    public void allow(Material material) {
        rules.remove(material);
        data.set("item-rules." + material.name(), null);
        save();
    }

    private void persist(Material material) {
        String path = "item-rules." + material.name();
        Rule rule = rules.get(material);
        data.set(path + ".mode", rule.mode().name());
        data.set(path + ".limit", rule.mode() == Mode.LIMIT ? rule.limit() : null);
        save();
    }

    // ── Server-wide crafted counters (for LIMIT) ───────────────────────────────

    public int getCraftedCount(Material material) {
        return data == null ? 0 : data.getInt("item-rules." + material.name() + ".crafted", 0);
    }

    public void setCraftedCount(Material material, int count) {
        data.set("item-rules." + material.name() + ".crafted", Math.max(0, count));
        save();
    }

    public void incrementCrafted(Material material, int by) {
        setCraftedCount(material, getCraftedCount(material) + by);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    /** Accepts "mace", "END_CRYSTAL", "minecraft:respawn_anchor", etc. */
    public static Material parseMaterial(String input) {
        if (input == null) {
            return null;
        }
        Material material = Material.matchMaterial(input);
        return material != null ? material : Material.getMaterial(input.toUpperCase(Locale.ROOT));
    }

    /** Turns END_CRYSTAL into "End Crystal" for messages. */
    public static String displayName(Material material) {
        String[] words = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
        }
        return sb.toString();
    }
}
