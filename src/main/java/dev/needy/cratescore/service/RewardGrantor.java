package dev.needy.cratescore.service;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.model.Reward;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Delivers rewards safely: validated commands, overflow items are dropped instead of lost. */
public final class RewardGrantor {
    private final NeedyCratesCore plugin;

    public RewardGrantor(NeedyCratesCore plugin) { this.plugin = plugin; }

    public void grant(Player p, Crate c, Reward r, boolean duplicate) {
        if (duplicate) {
            run(p, c, r, r.duplicateCommands);
            if (r.duplicateMoney > 0) money(p, r.duplicateMoney);
            return;
        }
        if (r.item != null) giveItem(p, r.item);
        if (!r.commands.isEmpty()) run(p, c, r, r.commands);
        if (r.money > 0) money(p, r.money);
    }

    private void money(Player p, double amount) {
        if (!plugin.vault().deposit(p, amount)) {
            plugin.getLogger().warning("Could not pay " + amount + " to " + p.getName() + " (Vault/economy not available)");
        }
    }

    private void giveItem(Player p, ItemStack template) {
        List<ItemStack> out = new ArrayList<>();
        String keyCrate = plugin.keys().crateOf(template);
        if (keyCrate != null) {
            // A key used as a reward must never be copied verbatim (shared token) - mint fresh keys instead.
            Crate kc = plugin.crates().get(keyCrate);
            if (kc == null) return;
            for (int i = 0; i < template.getAmount(); i++) out.add(plugin.keys().create(kc));
        } else {
            out.add(template.clone());
        }
        for (ItemStack it : out) {
            for (ItemStack left : p.getInventory().addItem(it).values()) {
                p.getWorld().dropItem(p.getLocation(), left, d -> d.setOwner(p.getUniqueId()));
            }
        }
    }

    private void run(Player p, Crate c, Reward r, List<String> cmds) {
        for (String raw : cmds) {
            String filled = Msg.fill(raw, "player", p.getName(), "uuid", p.getUniqueId().toString(), "crate", c.id, "reward", r.id);
            if (!commandAllowed(filled)) {
                plugin.getLogger().warning("Blocked reward command in " + c.id + "/" + r.id + ": " + filled);
                continue;
            }
            String[] tc = split(filled);
            try {
                switch (tc[0]) {
                    case "player" -> p.performCommand(tc[1]);
                    case "message" -> p.sendMessage(Msg.parse(tc[1]));
                    case "broadcast" -> Bukkit.broadcast(Msg.parse(tc[1]));
                    default -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), tc[1]);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Reward command failed (" + c.id + "/" + r.id + "): " + filled + " -> " + e.getMessage());
            }
        }
    }

    /** Splits "[tag] body" into {tag, body}. Default tag is "console". */
    private String[] split(String cmd) {
        String c = cmd.trim();
        String tag = "console";
        if (c.startsWith("[")) {
            int end = c.indexOf(']');
            if (end > 0) {
                tag = c.substring(1, end).toLowerCase(Locale.ROOT);
                c = c.substring(end + 1).trim();
            }
        }
        if (c.startsWith("/")) c = c.substring(1);
        return new String[]{tag, c};
    }

    /** Validation used at load time, in the editor and right before execution. */
    public boolean commandAllowed(String cmd) {
        if (cmd == null) return false;
        String[] tc = split(cmd);
        if (tc[1].isEmpty()) return false;
        if (tc[0].equals("message") || tc[0].equals("broadcast")) return true;
        if (!(tc[0].equals("console") || tc[0].equals("player"))) return false;
        String root = tc[1].split("\\s+")[0].toLowerCase(Locale.ROOT);
        int colon = root.indexOf(':');
        if (colon >= 0) root = root.substring(colon + 1);
        for (String blocked : plugin.getConfig().getStringList("security.blocked-commands")) {
            if (blocked.equalsIgnoreCase(root)) return false;
        }
        return true;
    }
}
