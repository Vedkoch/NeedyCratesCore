package dev.needy.cratescore.service;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Physical + virtual keys.
 * Anti-duplication: every physical key carries a unique random token. The first time a token is redeemed it is
 * recorded permanently; any further item carrying the same token (creative copy, dupe glitch, ...) is destroyed
 * on sight instead of being honoured.
 */
public final class KeyManager {
    private final NeedyCratesCore plugin;
    private final NamespacedKey crateKey;
    private final NamespacedKey tokenKey;

    public KeyManager(NeedyCratesCore plugin) {
        this.plugin = plugin;
        this.crateKey = new NamespacedKey(plugin, "key_crate");
        this.tokenKey = new NamespacedKey(plugin, "key_token");
    }

    public ItemStack create(Crate c) {
        ItemStack it = new ItemStack(c.keyMaterial);
        ItemMeta m = it.getItemMeta();
        String name = (c.keyName == null || c.keyName.isBlank()) ? c.displayName + " Key" : c.keyName;
        m.displayName(Msg.item(name));
        if (!c.keyLore.isEmpty()) {
            List<Component> lore = new ArrayList<>();
            for (String s : c.keyLore) lore.add(Msg.item(s));
            m.lore(lore);
        }
        if (c.keyGlow) m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(crateKey, PersistentDataType.STRING, c.id);
        m.getPersistentDataContainer().set(tokenKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        it.setItemMeta(m);
        return it;
    }

    public String crateOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(crateKey, PersistentDataType.STRING);
    }

    private String tokenOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(tokenKey, PersistentDataType.STRING);
    }

    public boolean isKey(ItemStack it) { return crateOf(it) != null; }

    private boolean redeemed(String token) { return token == null || plugin.storage().has("used:" + token); }

    // ---- virtual -----------------------------------------------------------------------------------------------

    public int virtual(UUID id, String crate) { return plugin.storage().getInt("vk:" + id + ":" + crate); }

    public void addVirtual(UUID id, String crate, int delta) { plugin.storage().incr("vk:" + id + ":" + crate, delta); }

    private boolean virtualAllowed(Crate c) {
        return c.virtualKeys && plugin.getConfig().getBoolean("keys.virtual-enabled", true);
    }

    // ---- physical ----------------------------------------------------------------------------------------------

    public int physical(Player p, Crate c) {
        int n = 0;
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && c.id.equals(crateOf(it)) && !redeemed(tokenOf(it))) n++;
        }
        return n;
    }

    public int total(Player p, Crate c) {
        return physical(p, c) + (virtualAllowed(c) ? virtual(p.getUniqueId(), c.id) : 0);
    }

    public void give(Player target, Crate c, int amount, boolean virtual) {
        if (virtual) {
            addVirtual(target.getUniqueId(), c.id, amount);
            return;
        }
        for (int i = 0; i < amount; i++) {
            for (ItemStack left : target.getInventory().addItem(create(c)).values()) {
                target.getWorld().dropItem(target.getLocation(), left, d -> d.setOwner(target.getUniqueId()));
            }
        }
    }

    /**
     * Consumes up to {@code amount} keys: physical first (held slot first), then virtual.
     * Must run on the main thread. Returns how many keys were really consumed.
     */
    public int consume(Player p, Crate c, int amount) {
        int taken = 0;
        PlayerInventory inv = p.getInventory();
        int held = inv.getHeldItemSlot();
        List<Integer> order = new ArrayList<>();
        order.add(held);
        for (int i = 0; i < 36; i++) if (i != held) order.add(i);

        for (int slot : order) {
            if (taken >= amount) break;
            ItemStack it = inv.getItem(slot);
            if (it == null || !c.id.equals(crateOf(it))) continue;
            if (redeem(p, it)) taken++;
            inv.setItem(slot, null); // removes the whole stack: stacked keys can only come from duplication
        }
        if (taken < amount) {
            ItemStack off = inv.getItemInOffHand();
            if (off != null && c.id.equals(crateOf(off))) {
                if (redeem(p, off)) taken++;
                inv.setItemInOffHand(null);
            }
        }
        if (taken < amount && virtualAllowed(c)) {
            int use = Math.min(virtual(p.getUniqueId(), c.id), amount - taken);
            if (use > 0) {
                addVirtual(p.getUniqueId(), c.id, -use);
                taken += use;
            }
        }
        return taken;
    }

    /** Marks the token as used. Returns false (and logs) when the key was already redeemed, i.e. a duplicate. */
    private boolean redeem(Player p, ItemStack it) {
        String token = tokenOf(it);
        if (redeemed(token)) {
            plugin.getLogger().warning("Destroyed a duplicated/invalid crate key held by " + p.getName());
            return false;
        }
        plugin.storage().set("used:" + token, "1");
        if (it.getAmount() > 1) {
            plugin.getLogger().warning("Destroyed " + (it.getAmount() - 1) + " duplicated key(s) stacked with a valid key held by " + p.getName());
        }
        return true;
    }
}
