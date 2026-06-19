package me.hkxzr.smprules.rules;

import me.hkxzr.smprules.SmpRulesPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

/**
 * Rule: the locator bar is hidden for everyone EXCEPT whoever is currently
 * carrying the Mace. That player is broadcast to every other player's locator
 * bar from anywhere on the map, turning the Mace holder into a visible target.
 *
 * How it works: Minecraft drives the locator bar with two entity attributes —
 * WAYPOINT_TRANSMIT_RANGE (how far you are shown to others) and
 * WAYPOINT_RECEIVE_RANGE (how far you can see others). We set every player's
 * transmit range to 0 (invisible on the bar) and only raise it for the Mace
 * holder, while giving everyone a large receive range so they can see the
 * holder from across the world. No packets, no NMS — just attributes.
 *
 * Configure under "locator-bar" in config.yml.
 */
public final class MaceLocatorRule implements Listener {

    private final SmpRulesPlugin plugin;
    private BukkitTask task;

    public MaceLocatorRule(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    /** Starts the repeating holder check, if the feature is enabled in config. */
    public void start() {
        if (!plugin.getConfig().getBoolean("locator-bar.mace-holder-visible", true)) {
            return;
        }
        long interval = Math.max(1L, plugin.getConfig().getLong("locator-bar.check-interval-ticks", 20L));
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::updateAll, 1L, interval);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (task == null) {
            return; // feature disabled
        }
        // Apply immediately so a joining player doesn't briefly see the bar.
        apply(event.getPlayer());
    }

    private void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    private void apply(Player player) {
        double range = plugin.getConfig().getDouble("locator-bar.range", 10000.0);
        // Everyone can receive waypoints from anywhere (so they can see the holder).
        setRange(player, Attribute.WAYPOINT_RECEIVE_RANGE, range);
        // Only the Mace holder is broadcast; everyone else is hidden.
        setRange(player, Attribute.WAYPOINT_TRANSMIT_RANGE, holdsMace(player) ? range : 0.0);
    }

    private void setRange(Player player, Attribute attribute, double value) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || instance.getBaseValue() == value) {
            return;
        }
        // setBaseValue clamps to the attribute's own min/max, so an oversized
        // configured range simply caps out at maximum visibility — no throw.
        instance.setBaseValue(value);
    }

    private boolean holdsMace(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (ItemStack item : inventory.getStorageContents()) {
            if (item != null && item.getType() == Material.MACE) {
                return true;
            }
        }
        return inventory.getItemInOffHand().getType() == Material.MACE;
    }
}
