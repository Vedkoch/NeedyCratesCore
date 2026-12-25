package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.model.Reward;
import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Reward preview. Shows only rewards this player can actually win, with their real chance. */
public final class PreviewGui extends PagedGui {
    private final Player player;
    private final Crate crate;
    private final Gui back;

    public PreviewGui(NeedyCratesCore plugin, Player player, Crate crate, Gui back) {
        super(plugin);
        this.player = player;
        this.crate = crate;
        this.back = back;
        create(54, Msg.parse(plugin.getConfig().getString("gui.titles.preview", "<dark_gray>Preview: %crate%"), "crate", crate.displayName));
        render();
    }

    @Override
    protected List<Entry> entries() {
        List<Reward> pool = plugin.crates().eligible(player, crate);
        double total = 0;
        for (Reward r : pool) total += r.weight;
        boolean admin = player.hasPermission("needycrates.admin");
        List<Entry> out = new ArrayList<>();
        for (Reward r : pool) {
            ItemStack it = r.icon();
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add("<gray>Chance: <yellow>" + String.format(Locale.ROOT, "%.2f%%", r.weight / total * 100.0));
            if (r.unique) lore.add("<gold>Unique reward");
            if (admin) lore.add("<dark_gray>id: " + r.id + "  weight: " + r.weight);
            Items.addLore(it, lore);
            out.add(new Entry(it, null));
        }
        return out;
    }

    @Override
    protected void bottom() {
        set(49, back != null ? Items.nav(plugin, "back") : Items.nav(plugin, "close"), e -> {
            if (back != null) back.open(player);
            else player.closeInventory();
        });
        set(47, Items.simple(Material.TRIPWIRE_HOOK, "<yellow>Your keys",
                "<gray>Total: <white>" + plugin.keys().total(player, crate),
                "<gray>Physical: <white>" + plugin.keys().physical(player, crate)), null);
    }
}
