package me.hkxzr.smprules.rules;

import me.hkxzr.smprules.SmpRulesPlugin;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * Rule: End Crystals deal no damage to players.
 *
 * When an End Crystal explodes, the damage it would deal to a player is
 * cancelled. The explosion itself still happens (visuals, block damage per the
 * server's game rules) — only the player damage is removed. This is the usual
 * way to switch off "crystal PvP".
 *
 * Toggle in config.yml: crystals.damage-players (set true to restore vanilla
 * behaviour without removing the rule).
 */
public class CrystalDamageListener implements Listener {

    private final SmpRulesPlugin plugin;

    public CrystalDamageListener(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCrystalDamage(EntityDamageByEntityEvent event) {
        // Let admins flip back to vanilla without touching code.
        if (plugin.getConfig().getBoolean("crystals.damage-players", false)) {
            return;
        }

        // Only protect players...
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        // ...and only from an End Crystal's explosion.
        if (event.getDamager() instanceof EnderCrystal) {
            event.setCancelled(true);
        }
    }
}
