package me.hkxzr.smprules.rules;

import me.hkxzr.smprules.SmpRulesPlugin;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * Rule: Respawn Anchors deal no damage to players.
 *
 * Charging a Respawn Anchor in a dimension where it can't be used makes it
 * explode. Minecraft labels that explosion (and the equivalent obstructed-bed
 * explosion) with the BAD_RESPAWN_POINT damage type — the well-known
 * "[Intentional Game Design]" death. We cancel that damage for players. The
 * block still explodes; only the player damage is removed.
 *
 * NOTE: Minecraft uses ONE damage type for both anchors and beds, so this also
 * stops bed explosions hurting players. That is normally what an SMP wants. An
 * anchor-only version isn't cleanly possible at damage time (by then the source
 * block is already gone) — ask if you need it and we'll track it at the source.
 *
 * Toggle in config.yml: respawn-anchors.damage-players (set true for vanilla).
 */
public class RespawnAnchorDamageListener implements Listener {

    private final SmpRulesPlugin plugin;

    public RespawnAnchorDamageListener(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onAnchorDamage(EntityDamageEvent event) {
        // Let admins flip back to vanilla without touching code.
        if (plugin.getConfig().getBoolean("respawn-anchors.damage-players", false)) {
            return;
        }

        // Only protect players.
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        // The "bad respawn point" explosion covers respawn anchors and beds.
        if (event.getDamageSource().getDamageType() == DamageType.BAD_RESPAWN_POINT) {
            event.setCancelled(true);
        }
    }
}
