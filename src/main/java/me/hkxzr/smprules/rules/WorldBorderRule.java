package me.hkxzr.smprules.rules;

import me.hkxzr.smprules.SmpRulesPlugin;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * Rule: apply a fixed world border to every world.
 *
 * The configured size is the full width (so 3000 = 1500 blocks from the centre).
 * The Nether border is set to 1/8 of that, with its centre also divided by 8,
 * so the two borders line up in coordinates.
 *
 * Applied to all loaded worlds on startup, and to any world that loads later.
 * Configure under "world-border" in config.yml.
 */
public final class WorldBorderRule implements Listener {

    private final SmpRulesPlugin plugin;

    public WorldBorderRule(SmpRulesPlugin plugin) {
        this.plugin = plugin;
    }

    public void applyAll() {
        if (!enabled()) {
            return;
        }
        for (World world : plugin.getServer().getWorlds()) {
            apply(world);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (enabled()) {
            apply(event.getWorld());
        }
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("world-border.enabled", true);
    }

    private void apply(World world) {
        double size = plugin.getConfig().getDouble("world-border.size", 3000.0);
        double centerX = plugin.getConfig().getDouble("world-border.center-x", 0.0);
        double centerZ = plugin.getConfig().getDouble("world-border.center-z", 0.0);

        if (world.getEnvironment() == World.Environment.NETHER) {
            size /= 8.0;
            centerX /= 8.0;
            centerZ /= 8.0;
        }

        WorldBorder border = world.getWorldBorder();
        border.setCenter(centerX, centerZ);
        border.setSize(size);
    }
}
