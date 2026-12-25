package dev.needy.cratescore.util;

import dev.needy.cratescore.NeedyCratesCore;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class Items {
    private Items() {}

    public static Material material(String name, Material def) {
        if (name == null || name.isBlank()) return def;
        Material m = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return (m == null || m.isAir() || !m.isItem()) ? def : m;
    }

    public static ItemStack named(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Msg.item(name));
        if (lore != null && !lore.isEmpty()) {
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(Msg.item(s));
            meta.lore(l);
        }
        it.setItemMeta(meta);
        return it;
    }

    public static ItemStack simple(Material m, String name, String... lore) {
        return named(m, name, Arrays.asList(lore));
    }

    public static ItemStack addLore(ItemStack it, List<String> lines) {
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        List<Component> l = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        for (String s : lines) l.add(Msg.item(s));
        meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }

    public static ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setHideTooltip(true);
        it.setItemMeta(meta);
        return it;
    }

    public static ItemStack filler(NeedyCratesCore plugin) {
        return pane(material(plugin.getConfig().getString("gui.filler.material"), Material.GRAY_STAINED_GLASS_PANE));
    }

    public static ItemStack nav(NeedyCratesCore plugin, String key) {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("gui.nav." + key);
        Material m = material(s == null ? null : s.getString("material"), Material.ARROW);
        String name = s == null ? "<yellow>" + key : s.getString("name", "<yellow>" + key);
        return named(m, name, null);
    }

    /** Builds an item from a hand-written config section (material/amount/name/lore/enchants/glow). */
    public static ItemStack fromSection(ConfigurationSection s) {
        if (s == null) return null;
        Material m = material(s.getString("material"), null);
        if (m == null) return null;
        int amount = Math.max(1, Math.min(s.getInt("amount", 1), m.getMaxStackSize()));
        ItemStack it = new ItemStack(m, amount);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            if (s.getString("name") != null) meta.displayName(Msg.item(s.getString("name")));
            List<String> lore = s.getStringList("lore");
            if (!lore.isEmpty()) {
                List<Component> l = new ArrayList<>();
                for (String line : lore) l.add(Msg.item(line));
                meta.lore(l);
            }
            ConfigurationSection ench = s.getConfigurationSection("enchants");
            if (ench != null) {
                for (String key : ench.getKeys(false)) {
                    Enchantment e = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key.toLowerCase(Locale.ROOT)));
                    if (e != null) meta.addEnchant(e, Math.max(1, ench.getInt(key, 1)), true);
                }
            }
            if (s.getBoolean("glow", false)) meta.setEnchantmentGlintOverride(true);
            it.setItemMeta(meta);
        }
        return it;
    }

    public static String pretty(Material m) {
        StringBuilder sb = new StringBuilder();
        for (String w : m.name().toLowerCase(Locale.ROOT).split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    public static int freeSlots(Player p) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            if (it == null || it.getType().isAir()) n++;
        }
        return n;
    }
}
