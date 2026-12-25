package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.util.Items;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Base class for every plugin inventory. GuiListener cancels ALL interaction with these inventories. */
public abstract class Gui implements InventoryHolder {
    protected final NeedyCratesCore plugin;
    protected Inventory inv;
    private final Map<Integer, Consumer<InventoryClickEvent>> handlers = new HashMap<>();

    protected Gui(NeedyCratesCore plugin) { this.plugin = plugin; }

    protected void create(int size, Component title) {
        this.inv = Bukkit.createInventory(this, size, title);
    }

    protected void set(int slot, ItemStack item, Consumer<InventoryClickEvent> click) {
        inv.setItem(slot, item);
        if (click != null) handlers.put(slot, click);
        else handlers.remove(slot);
    }

    protected void clearAll() {
        inv.clear();
        handlers.clear();
    }

    protected void fillEmpty() {
        ItemStack f = Items.filler(plugin);
        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItem(i) == null) inv.setItem(i, f.clone());
        }
    }

    public void open(Player p) { p.openInventory(inv); }

    public void handle(InventoryClickEvent e) {
        Consumer<InventoryClickEvent> h = handlers.get(e.getRawSlot());
        if (h != null) h.accept(e);
    }

    public void onClose(Player p) {}

    @Override
    public Inventory getInventory() { return inv; }
}
