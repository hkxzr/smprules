package me.hkxzr.smprules;

import me.hkxzr.smprules.combat.CombatListener;
import me.hkxzr.smprules.command.DimensionCommand;
import me.hkxzr.smprules.command.SmpRulesCommand;
import me.hkxzr.smprules.dimensions.DimensionGate;
import me.hkxzr.smprules.items.ItemRuleListener;
import me.hkxzr.smprules.items.ItemRules;
import me.hkxzr.smprules.rules.CrystalDamageListener;
import me.hkxzr.smprules.rules.MaceLocatorRule;
import me.hkxzr.smprules.rules.RespawnAnchorDamageListener;
import me.hkxzr.smprules.rules.WorldBorderRule;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class SmpRulesPlugin extends JavaPlugin {

    private ItemRules itemRules;
    private MaceLocatorRule maceLocator;

    @Override
    public void onEnable() {
        // Copies config.yml out of the jar on first run if it isn't there yet.
        saveDefaultConfig();

        PluginManager pm = getServer().getPluginManager();

        // ── Item limitations ────────────────────────────────────────────────────
        // Banned / limited items, managed live via /smprules. Replaces the old
        // hardcoded one-Mace rule (now just "MACE limited to 1" in items.yml).
        itemRules = new ItemRules(this);
        itemRules.load();
        pm.registerEvents(new ItemRuleListener(this, itemRules), this);
        register("smprules", new SmpRulesCommand(this, itemRules));

        // ── Explosion-damage safety nets ─────────────────────────────────────────
        pm.registerEvents(new CrystalDamageListener(this), this);
        pm.registerEvents(new RespawnAnchorDamageListener(this), this);

        // ── Combat rules ──────────────────────────────────────────────────────────
        // Combat-log punishment, no elytra in combat, no elytra-macing.
        pm.registerEvents(new CombatListener(this), this);

        // ── World border ────────────────────────────────────────────────────────
        WorldBorderRule worldBorder = new WorldBorderRule(this);
        pm.registerEvents(worldBorder, this);
        worldBorder.applyAll();

        // ── Locator bar ───────────────────────────────────────────────────────────
        // Only the Mace holder is visible; everyone else is hidden.
        maceLocator = new MaceLocatorRule(this);
        pm.registerEvents(maceLocator, this);
        maceLocator.start();

        // ── Dimension gate ────────────────────────────────────────────────────────
        // Open/close the Nether and End via /dimension. Both start closed.
        DimensionGate dimensionGate = new DimensionGate(this);
        dimensionGate.load();
        pm.registerEvents(dimensionGate, this);
        register("dimension", new DimensionCommand(dimensionGate));

        getLogger().info("SmpRules enabled.");
    }

    @Override
    public void onDisable() {
        if (maceLocator != null) {
            maceLocator.stop();
        }
        getLogger().info("SmpRules disabled.");
    }

    /** Reloads config.yml and items.yml. Used by /smprules reload. */
    public void reloadRules() {
        reloadConfig();
        if (itemRules != null) {
            itemRules.load();
        }
    }

    /** Wires a command's executor (and tab completer, if it is one). */
    private void register(String name, CommandExecutor handler) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Command '" + name + "' is missing from plugin.yml.");
            return;
        }
        command.setExecutor(handler);
        if (handler instanceof TabCompleter completer) {
            command.setTabCompleter(completer);
        }
    }
}
