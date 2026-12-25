package dev.needy.cratescore.listener;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.gui.Gui;
import org.bukkit.GameMode;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

import java.util.logging.Level;

/** Makes every plugin GUI read-only: nothing can be taken out, put in, dragged or shift-moved. */
public final class GuiListener implements Listener {
    private final NeedyCratesCore plugin;

    public GuiListener(NeedyCratesCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof Gui gui)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == top) {
            try {
                gui.handle(e);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "GUI handler error", ex);
            }
        }
        if (p.getGameMode() == GameMode.CREATIVE) Bukkit.getScheduler().runTask(plugin, p::updateInventory);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Gui) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Gui gui && e.getPlayer() instanceof Player p) gui.onClose(p);
    }
}
