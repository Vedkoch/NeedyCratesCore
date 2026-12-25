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

/** Edit a single reward: weight, name, item, commands, money, permissions, announce/unique flags. */
public final class RewardDetailGui extends Gui {
    private final Player player;
    private final Crate crate;
    private final Reward reward;
    private final Gui back;

    public RewardDetailGui(NeedyCratesCore plugin, Player player, Crate crate, Reward reward, Gui back) {
        super(plugin);
        this.player = player;
        this.crate = crate;
        this.reward = reward;
        this.back = back;
        create(27, Msg.parse(plugin.getConfig().getString("gui.titles.detail", "<dark_gray>Reward: %reward%"), "reward", reward.id));
        build();
    }

    private void changed() {
        plugin.crates().markDirty();
        build();
    }

    private void weight(double delta) {
        reward.weight = Math.max(0.01, Math.round((reward.weight + delta) * 100.0) / 100.0);
        changed();
    }

    private void build() {
        clearAll();
        ItemStack f = Items.filler(plugin);
        for (int i = 0; i < 27; i++) set(i, f.clone(), null);

        set(4, reward.icon(), null);
        set(9, Items.simple(Material.RED_CONCRETE, "<red>Weight -10"), e -> weight(-10));
        set(10, Items.simple(Material.RED_STAINED_GLASS_PANE, "<red>Weight -1"), e -> weight(-1));
        set(11, Items.simple(Material.PAPER, "<yellow>Weight: <white>" + reward.weight,
                "<gray>Higher = more likely", "<gray>Chance = weight / total weight"), null);
        set(12, Items.simple(Material.LIME_STAINED_GLASS_PANE, "<green>Weight +1"), e -> weight(1));
        set(13, Items.simple(Material.LIME_CONCRETE, "<green>Weight +10"), e -> weight(10));

        set(15, Items.simple(reward.announce ? Material.LIME_DYE : Material.GRAY_DYE,
                "<yellow>Announce globally: " + (reward.announce ? "<green>yes" : "<red>no"), "<gray>Click to toggle"), e -> {
            reward.announce = !reward.announce;
            changed();
        });
        set(16, Items.simple(reward.unique ? Material.LIME_DYE : Material.GRAY_DYE,
                "<yellow>Unique (duplicate handling): " + (reward.unique ? "<green>yes" : "<red>no"), "<gray>Click to toggle"), e -> {
            reward.unique = !reward.unique;
            changed();
        });

        set(19, Items.simple(Material.NAME_TAG, "<yellow>Set display name", "<gray>Current: <white>" + (reward.name == null ? "(auto)" : reward.name)),
                e -> prompt("prompt-name", in -> reward.name = in.equalsIgnoreCase("none") ? null : in));
        List<String> cmdLore = new ArrayList<>();
        cmdLore.add("<gray>Left-click: add a command");
        cmdLore.add("<gray>Placeholders: %player% %uuid% %crate% %reward%");
        for (String c : reward.commands) cmdLore.add("<dark_gray>- " + c.replace("<", "\\<"));
        set(20, Items.named(Material.COMMAND_BLOCK, "<yellow>Commands (" + reward.commands.size() + ")", cmdLore), e ->
                prompt("prompt-command", in -> {
                    String cmd = in.startsWith("/") ? in.substring(1) : in;
                    if (plugin.grantor().commandAllowed(cmd)) reward.commands.add(cmd);
                    else Msg.send(player, "command-blocked");
                }));
        set(21, Items.simple(Material.BARRIER, "<red>Clear all commands"), e -> {
            reward.commands.clear();
            changed();
        });
        set(22, Items.simple(Material.SHIELD, "<yellow>Required permission",
                "<gray>Current: <white>" + (reward.permission.isBlank() ? "(none)" : reward.permission)),
                e -> prompt("prompt-permission", in -> reward.permission = in.equalsIgnoreCase("none") ? "" : in));
        set(23, Items.simple(Material.IRON_BARS, "<yellow>Excluding permission",
                "<gray>Current: <white>" + (reward.excludePermission.isBlank() ? "(none)" : reward.excludePermission)),
                e -> prompt("prompt-exclude", in -> reward.excludePermission = in.equalsIgnoreCase("none") ? "" : in));
        set(24, Items.simple(Material.GOLD_INGOT, "<yellow>Vault money: <white>" + reward.money,
                "<gray>Needs Vault + an economy plugin"), e ->
                prompt("prompt-money", in -> {
                    try {
                        reward.money = Math.max(0, Double.parseDouble(in));
                    } catch (NumberFormatException ex) {
                        Msg.send(player, "invalid-number");
                    }
                }));
        set(25, Items.simple(Material.CHEST, "<yellow>Replace item", "<gray>Click with an item on your cursor",
                "<gray>(shift-click removes the item)"), e -> {
            ItemStack cur = e.getCursor();
            if (e.isShiftClick()) {
                reward.item = null;
                changed();
            } else if (cur != null && !cur.getType().isAir()) {
                reward.item = cur.clone();
                changed();
            } else {
                Msg.send(player, "cursor-empty");
            }
        });
        set(26, Items.nav(plugin, "back"), e -> {
            if (back != null) back.open(player);
            else player.closeInventory();
        });
    }

    private void prompt(String key, java.util.function.Consumer<String> apply) {
        plugin.prompts().ask(player, key, in -> {
            if (in != null) apply.accept(in);
            plugin.crates().markDirty();
            build();
            open(player);
        });
    }
}
