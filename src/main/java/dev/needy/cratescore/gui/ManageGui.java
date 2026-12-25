package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Crate management GUI (/crates editor). */
public final class ManageGui extends PagedGui {
    private final Player player;

    public ManageGui(NeedyCratesCore plugin, Player player) {
        super(plugin);
        this.player = player;
        create(54, Msg.parse(plugin.getConfig().getString("gui.titles.manage", "<dark_gray>Crate Management")));
        render();
    }

    @Override
    protected List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (Crate c : plugin.crates().all()) {
            ItemStack it = c.iconItem();
            Items.addLore(it, List.of(
                    "",
                    "<gray>ID: <white>" + c.id,
                    "<gray>Rewards: <white>" + c.rewards.size() + "  <gray>Locations: <white>" + c.locations.size(),
                    "<gray>Animation: <white>" + c.animation + "  <gray>Duplicates: <white>" + c.duplicateMode,
                    "",
                    "<yellow>Left-click: <gray>edit rewards",
                    "<yellow>Right-click: <gray>preview",
                    "<yellow>Shift-left: <gray>give yourself a key",
                    "<yellow>Shift-right: <gray>cycle animation"));
            out.add(new Entry(it, e -> {
                ClickType t = e.getClick();
                if (t == ClickType.SHIFT_LEFT) {
                    plugin.keys().give(player, c, 1, false);
                    Msg.send(player, "key-received", "amount", "1", "crate", c.displayName);
                } else if (t == ClickType.SHIFT_RIGHT) {
                    c.animation = c.animation.next();
                    plugin.crates().markDirty();
                    render();
                } else if (t.isRightClick()) {
                    new PreviewGui(plugin, player, c, this).open(player);
                } else if (t.isLeftClick()) {
                    new RewardEditorGui(plugin, player, c, this).open(player);
                }
            }));
        }
        return out;
    }

    @Override
    protected void bottom() {
        set(49, Items.nav(plugin, "close"), e -> player.closeInventory());
        set(47, Items.simple(Material.BOOK, "<gold>Create a crate", "<gray>/crates create <id> [name]",
                "<gray>/crates setlocation <id>"), null);
    }
}
