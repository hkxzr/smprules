package me.hkxzr.smprules.combat;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tracks two timestamps per player: when they were last in PvP combat, and when
 * they last glided with an elytra. The combat listener reads these to enforce
 * the combat rules (no logging out, no elytra in combat, no elytra-macing).
 */
public final class CombatTracker {

    private final Map<UUID, Long> lastCombat = new HashMap<>();
    private final Map<UUID, Long> lastGlide = new HashMap<>();

    public void tag(Player player) {
        lastCombat.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public boolean isInCombat(Player player, long withinMillis) {
        Long when = lastCombat.get(player.getUniqueId());
        return when != null && System.currentTimeMillis() - when < withinMillis;
    }

    public void markGlide(Player player) {
        lastGlide.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public boolean glidedWithin(Player player, long withinMillis) {
        Long when = lastGlide.get(player.getUniqueId());
        return when != null && System.currentTimeMillis() - when < withinMillis;
    }

    public void clear(Player player) {
        lastCombat.remove(player.getUniqueId());
        lastGlide.remove(player.getUniqueId());
    }
}
