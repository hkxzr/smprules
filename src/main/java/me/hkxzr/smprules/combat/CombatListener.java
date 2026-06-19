package me.hkxzr.smprules.combat;

import me.hkxzr.smprules.SmpRulesPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

/**
 * Enforces the SMP combat rules:
 *   - Combat logging: kill players who disconnect while in combat (they drop gear).
 *   - No elytra in combat: a combat-tagged player can't start gliding (and is
 *     dropped out of a glide the moment they get tagged).
 *   - No elytra-macing: a Mace hit landed while gliding (or just after) is cancelled.
 *
 * "In combat" = took or dealt a PvP hit within combat.tag-seconds.
 */
public final class CombatListener implements Listener {

    private final SmpRulesPlugin plugin;
    private final CombatTracker tracker = new CombatTracker();

    public CombatListener(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    private long tagMillis() {
        return plugin.getConfig().getLong("combat.tag-seconds", 15L) * 1000L;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPvpDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolveAttacker(event);
        if (attacker == null || attacker.equals(victim)) {
            return;
        }

        // No elytra-macing: a direct Mace melee hit while gliding (or within the
        // grace window after gliding) is the elytra-mace setup — cancel it.
        if (plugin.getConfig().getBoolean("combat.no-elytra-mace", true)
                && event.getDamager() instanceof Player
                && attacker.getInventory().getItemInMainHand().getType() == Material.MACE) {
            long grace = plugin.getConfig().getLong("combat.elytra-mace-grace-ms", 2000L);
            if (attacker.isGliding() || tracker.glidedWithin(attacker, grace)) {
                event.setCancelled(true);
                attacker.sendMessage(Component.text("No elytra-macing on this server.", NamedTextColor.RED));
                return;
            }
        }

        // A real PvP hit landed — tag both players.
        boolean stopGlide = plugin.getConfig().getBoolean("combat.no-elytra-in-combat", true);
        tagPlayer(attacker, stopGlide);
        tagPlayer(victim, stopGlide);
    }

    @EventHandler
    public void onToggleGlide(EntityToggleGlideEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        tracker.markGlide(player);
        if (event.isGliding()
                && plugin.getConfig().getBoolean("combat.no-elytra-in-combat", true)
                && tracker.isInCombat(player, tagMillis())) {
            event.setCancelled(true);
            player.sendMessage(Component.text(
                    "You can't use an elytra while in combat.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (plugin.getConfig().getBoolean("combat.punish-combat-log", true)
                && !player.isDead() && player.getHealth() > 0.0
                && tracker.isInCombat(player, tagMillis())) {
            Bukkit.broadcast(Component.text(
                    player.getName() + " logged out while in combat!", NamedTextColor.RED));
            player.setHealth(0.0); // dies on disconnect, dropping their gear
        }
        tracker.clear(player);
    }

    private void tagPlayer(Player player, boolean stopGlide) {
        tracker.tag(player);
        if (stopGlide && player.isGliding()) {
            player.setGliding(false);
        }
    }

    private Player resolveAttacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player direct) {
            return direct;
        }
        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player shooter) {
                return shooter;
            }
        }
        return null;
    }
}
