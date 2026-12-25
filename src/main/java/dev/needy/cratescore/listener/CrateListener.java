package dev.needy.cratescore.listener;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.gui.PreviewGui;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;

/** Crate blocks, key protection, join/quit handling. */
public final class CrateListener implements Listener {
    private final NeedyCratesCore plugin;

    public CrateListener(NeedyCratesCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.LEFT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Crate c = plugin.crates().at(b);
        if (c == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (a == Action.LEFT_CLICK_BLOCK) {
            if (p.hasPermission("needycrates.preview")) new PreviewGui(plugin, p, c, null).open(p);
            else Msg.send(p, "no-permission");
            return;
        }
        plugin.opener().tryOpen(p, c, p.isSneaking() && c.multiOpen > 1);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) {
        if (plugin.crates().at(e.getBlock()) != null) e.setCancelled(true);
    }

    /** Keys are tripwire hooks by default - never let players place them as blocks. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.keys().isKey(e.getItemInHand())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.crates().at(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.crates().at(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (touchesCrate(e.getBlocks())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (touchesCrate(e.getBlocks())) e.setCancelled(true);
    }

    private boolean touchesCrate(List<Block> blocks) {
        for (Block b : blocks) if (plugin.crates().at(b) != null) return true;
        return false;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) plugin.opener().processPending(p);
        }, 20L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        plugin.opener().onQuit(e.getPlayer());
        plugin.prompts().clear(e.getPlayer().getUniqueId());
    }
}
