package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Player-facing list of all crates (opened by /crates). */
public final class BrowserGui extends PagedGui {
    private final Player player;

    public BrowserGui(NeedyCratesCore plugin, Player player) {
        super(plugin);
        this.player = player;
        create(54, Msg.parse(plugin.getConfig().getString("gui.titles.browser", "<dark_gray>Crates")));
        render();
    }

    @Override
    protected List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        boolean guiOpen = plugin.getConfig().getBoolean("opening.allow-gui-open", false);
        for (Crate c : plugin.crates().all()) {
            ItemStack it = c.iconItem();
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add("<gray>Keys: <white>" + plugin.keys().total(player, c));
            lore.add("<gray>Opened: <white>" + plugin.storage().getInt("st:" + player.getUniqueId() + ":" + c.id));
            lore.add("");
            lore.add("<yellow>Left-click <gray>to preview rewards");
            if (guiOpen) lore.add("<yellow>Right-click <gray>to open");
            Items.addLore(it, lore);
            out.add(new Entry(it, e -> {
                if (e.getClick().isRightClick() && guiOpen) {
                    player.closeInventory();
                    plugin.opener().tryOpen(player, c, e.getClick().isShiftClick());
                } else if (player.hasPermission("needycrates.preview")) {
                    new PreviewGui(plugin, player, c, this).open(player);
                } else {
                    Msg.send(player, "no-permission");
                }
            }));
        }
        return out;
    }

    @Override
    protected void bottom() {
        set(49, Items.nav(plugin, "close"), e -> player.closeInventory());
        if (player.hasPermission("needycrates.admin")) {
            set(50, Items.simple(Material.COMMAND_BLOCK, "<gold>Crate Management", "<gray>Click to open the editor"),
                    e -> new ManageGui(plugin, player).open(player));
        }
    }
}
