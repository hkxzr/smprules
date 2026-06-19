package me.hkxzr.smprules.items;

import me.hkxzr.smprules.SmpRulesPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Enforces the limitations held in {@link ItemRules}:
 *   BAN   - cancels crafting, block placement, entity placement, and air use.
 *   LIMIT - caps how many of an item can be crafted server-wide.
 *
 * Bans are caught across the right events for each kind of item:
 *   - CraftItemEvent   : crafting anything banned/limited.
 *   - BlockPlaceEvent  : placing a banned block (e.g. Respawn Anchor).
 *   - EntityPlaceEvent : placing a banned entity-item (e.g. End Crystal, which
 *                        spawns an entity rather than a block).
 *   - PlayerInteractEvent (right-click air) : using a banned item in the air
 *                        (throwables, consumables, ...). Right-clicking blocks
 *                        is intentionally left alone so holding a banned item
 *                        never blocks opening a chest/door.
 *
 * Players with the "smprules.items.bypass" permission ignore all of this.
 */
public final class ItemRuleListener implements Listener {

    public static final String BYPASS_PERMISSION = "smprules.items.bypass";

    private final SmpRulesPlugin plugin;
    private final ItemRules rules;

    public ItemRuleListener(SmpRulesPlugin plugin, ItemRules rules) {
        this.plugin = plugin;
        this.rules = rules;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        Material result = event.getRecipe().getResult().getType();
        ItemRules.Rule rule = rules.getRule(result);
        if (rule == null) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (player.hasPermission(BYPASS_PERMISSION)) {
            return;
        }

        if (rule.mode() == ItemRules.Mode.BAN) {
            event.setCancelled(true);
            sendBanned(player, result);
            return;
        }

        // LIMIT mode.
        int max = rule.limit();
        int crafted = rules.getCraftedCount(result);
        if (crafted >= max) {
            event.setCancelled(true);
            player.sendMessage(Component.text(
                    "The limit of " + max + " " + ItemRules.displayName(result)
                            + " has been reached on this server.", NamedTextColor.RED));
            return;
        }
        // Block shift-click so a single action can't blow past the limit.
        if (event.isShiftClick()) {
            event.setCancelled(true);
            player.sendMessage(Component.text(
                    "Craft " + ItemRules.displayName(result) + " one at a time (no shift-click).",
                    NamedTextColor.YELLOW));
            return;
        }
        rules.incrementCrafted(result, 1);
        player.sendMessage(Component.text(
                "You crafted " + ItemRules.displayName(result) + " (" + (crafted + 1) + "/" + max
                        + " on the server).", NamedTextColor.GOLD));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlaceBlock(BlockPlaceEvent event) {
        if (isBanned(event.getBlockPlaced().getType()) && !event.getPlayer().hasPermission(BYPASS_PERMISSION)) {
            event.setCancelled(true);
            sendBanned(event.getPlayer(), event.getBlockPlaced().getType());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlaceEntity(EntityPlaceEvent event) {
        Player player = event.getPlayer();
        if (player == null || event.getHand() == null) {
            return;
        }
        ItemStack item = player.getInventory().getItem(event.getHand());
        if (item == null || !isBanned(item.getType()) || player.hasPermission(BYPASS_PERMISSION)) {
            return;
        }
        event.setCancelled(true);
        sendBanned(player, item.getType());
    }

    @EventHandler(ignoreCancelled = true)
    public void onUseInAir(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !isBanned(item.getType()) || event.getPlayer().hasPermission(BYPASS_PERMISSION)) {
            return;
        }
        event.setCancelled(true);
        sendBanned(event.getPlayer(), item.getType());
    }

    private boolean isBanned(Material material) {
        ItemRules.Rule rule = rules.getRule(material);
        return rule != null && rule.mode() == ItemRules.Mode.BAN;
    }

    private void sendBanned(Player player, Material material) {
        player.sendMessage(Component.text(
                ItemRules.displayName(material) + " is banned on this server.", NamedTextColor.RED));
    }
}
