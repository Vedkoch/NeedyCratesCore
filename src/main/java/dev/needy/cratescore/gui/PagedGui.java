package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.util.Items;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;

/** 54-slot GUI: 45 content slots, bottom row = navigation. Subclasses fill slots 46-51 in bottom(). */
public abstract class PagedGui extends Gui {
    protected record Entry(ItemStack item, Consumer<InventoryClickEvent> click) {}

    protected int page = 0;

    protected PagedGui(NeedyCratesCore plugin) { super(plugin); }

    protected abstract List<Entry> entries();

    protected void bottom() {}

    protected final void render() {
        clearAll();
        List<Entry> list = entries();
        int per = 45;
        int pages = Math.max(1, (list.size() + per - 1) / per);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < per; i++) {
            int idx = page * per + i;
            if (idx >= list.size()) break;
            Entry e = list.get(idx);
            set(i, e.item(), e.click());
        }
        ItemStack f = Items.filler(plugin);
        for (int i = 45; i < 54; i++) set(i, f.clone(), null);
        if (page > 0) set(45, Items.nav(plugin, "previous"), e -> { page--; render(); });
        if (page < pages - 1) set(53, Items.nav(plugin, "next"), e -> { page++; render(); });
        set(52, Items.simple(Material.PAPER, "<gray>Page <white>" + (page + 1) + "<gray>/<white>" + pages), null);
        bottom();
    }
}
