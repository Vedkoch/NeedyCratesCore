package dev.needy.cratescore.model;

import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class Reward {
    public final String id;
    public double weight = 1.0;
    /** MiniMessage display name override (optional for item rewards). */
    public String name;
    public Material iconMaterial = Material.PAPER;
    public ItemStack item;
    public List<String> commands = new ArrayList<>();
    public double money;
    /** Player must have this permission to be able to win the reward. */
    public String permission = "";
    /** Player must NOT have this permission to be able to win the reward. */
    public String excludePermission = "";
    public boolean announce;
    public boolean unique;
    public List<String> duplicateCommands = new ArrayList<>();
    public double duplicateMoney;

    public Reward(String id) { this.id = id; }

    public boolean usable() {
        return weight > 0 && (item != null || !commands.isEmpty() || money > 0);
    }

    public String displayName() {
        if (name != null && !name.isBlank()) return name;
        if (item != null) {
            ItemMeta meta = item.getItemMeta();
            String base = (meta != null && meta.hasDisplayName() && meta.displayName() != null)
                    ? Msg.serialize(meta.displayName())
                    : "<white>" + Items.pretty(item.getType());
            return item.getAmount() > 1 ? "<gray>" + item.getAmount() + "x</gray> " + base : base;
        }
        return "<white>" + id;
    }

    /** A fresh copy of the display icon. */
    public ItemStack icon() {
        if (item != null) {
            ItemStack it = item.clone();
            if (name != null && !name.isBlank()) {
                ItemMeta m = it.getItemMeta();
                m.displayName(Msg.item(name));
                it.setItemMeta(m);
            }
            return it;
        }
        return Items.named(iconMaterial, displayName(), null);
    }
}
