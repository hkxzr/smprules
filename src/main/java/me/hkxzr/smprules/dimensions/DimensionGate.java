package me.hkxzr.smprules.dimensions;

import me.hkxzr.smprules.SmpRulesPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;

import java.io.File;
import java.io.IOException;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Gate that decides whether players may enter the Nether and the End.
 *
 * State (which dimensions are open) lives in dimensions.yml and is changed live
 * from the /dimension command. Both dimensions start CLOSED so they can be
 * opened on the season schedule (Nether after 2 days, End after a week, etc.).
 *
 * Enforcement:
 *   - A closed dimension can't be entered through a portal (the travel is
 *     cancelled, with a throttled message so standing in a portal won't spam).
 *   - Closing a dimension sends everyone currently inside back to the overworld.
 *   - Logging in inside a closed dimension also sends you to the overworld.
 *
 * Leaving a dimension toward the overworld is always allowed.
 */
public final class DimensionGate implements Listener {

    private static final long MESSAGE_COOLDOWN_MS = 3000L;

    private final SmpRulesPlugin plugin;
    private final EnumSet<World.Environment> closed = EnumSet.noneOf(World.Environment.class);
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    private File file;
    private YamlConfiguration data;

    public DimensionGate(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    // ── Loading / saving ───────────────────────────────────────────────────────

    public void load() {
        closed.clear();
        file = new File(plugin.getDataFolder(), "dimensions.yml");
        if (!file.exists()) {
            writeDefaults();
        }
        data = YamlConfiguration.loadConfiguration(file);
        for (World.Environment env : gateable()) {
            if (!data.getBoolean("dimensions." + env.name() + ".open", false)) {
                closed.add(env);
            }
        }
        plugin.getLogger().info("Dimensions - Nether: " + (isOpen(World.Environment.NETHER) ? "open" : "closed")
                + ", End: " + (isOpen(World.Environment.THE_END) ? "open" : "closed") + ".");
    }

    private void writeDefaults() {
        YamlConfiguration def = new YamlConfiguration();
        def.options().setHeader(List.of(
                "Which dimensions players may enter. Manage live with /dimension:",
                "  /dimension open <nether|end>   -> allow entry",
                "  /dimension close <nether|end>  -> block entry (players inside are sent home)",
                "  /dimension status",
                "Both start closed so you can open them on your season schedule."));
        def.set("dimensions.NETHER.open", false);
        def.set("dimensions.THE_END.open", false);
        try {
            plugin.getDataFolder().mkdirs();
            def.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not write dimensions.yml: " + ex.getMessage());
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save dimensions.yml: " + ex.getMessage());
        }
    }

    private static EnumSet<World.Environment> gateable() {
        return EnumSet.of(World.Environment.NETHER, World.Environment.THE_END);
    }

    // ── State ──────────────────────────────────────────────────────────────────

    public boolean isOpen(World.Environment env) {
        return !closed.contains(env);
    }

    public void setOpen(World.Environment env, boolean open) {
        if (open) {
            closed.remove(env);
        } else {
            closed.add(env);
        }
        data.set("dimensions." + env.name() + ".open", open);
        save();
        if (!open) {
            evict(env);
        }
    }

    // ── Enforcement ────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        World.Environment target = destinationEnvironment(event);
        if (target == null || isOpen(target)) {
            return;
        }
        event.setCancelled(true);
        notifyClosed(event.getPlayer(), target);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        World.Environment env = player.getWorld().getEnvironment();
        if (closed.contains(env)) {
            // Logged in inside a closed dimension — send them home next tick
            // (teleporting during the join event itself is unreliable).
            plugin.getServer().getScheduler().runTask(plugin, () -> sendHome(player, env));
        }
    }

    /** The dimension this portal would drop the player into, or null if allowed. */
    private World.Environment destinationEnvironment(PlayerPortalEvent event) {
        Location to = event.getTo();
        if (to != null && to.getWorld() != null) {
            return to.getWorld().getEnvironment();
        }
        // Destination not resolved yet — infer from the portal type and origin.
        World from = event.getFrom().getWorld();
        if (from == null || from.getEnvironment() != World.Environment.NORMAL) {
            return null; // heading back toward the overworld is always allowed
        }
        return switch (event.getCause()) {
            case NETHER_PORTAL -> World.Environment.NETHER;
            case END_PORTAL -> World.Environment.THE_END;
            default -> null;
        };
    }

    private void evict(World.Environment env) {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getWorld().getEnvironment() == env) {
                sendHome(player, env);
            }
        }
    }

    private void sendHome(Player player, World.Environment env) {
        World overworld = overworld();
        if (overworld == null) {
            return;
        }
        player.teleport(overworld.getSpawnLocation());
        player.sendMessage(Component.text(
                "The " + label(env) + " is closed - you've been sent back to the overworld.",
                NamedTextColor.RED));
    }

    private void notifyClosed(Player player, World.Environment env) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(player.getUniqueId());
        if (last != null && now - last < MESSAGE_COOLDOWN_MS) {
            return;
        }
        lastMessage.put(player.getUniqueId(), now);
        player.sendMessage(Component.text(
                "The " + label(env) + " is closed right now.", NamedTextColor.RED));
    }

    private World overworld() {
        for (World world : plugin.getServer().getWorlds()) {
            if (world.getEnvironment() == World.Environment.NORMAL) {
                return world;
            }
        }
        return plugin.getServer().getWorlds().isEmpty() ? null : plugin.getServer().getWorlds().get(0);
    }

    public static String label(World.Environment env) {
        return switch (env) {
            case NETHER -> "Nether";
            case THE_END -> "End";
            default -> env.name();
        };
    }
}
