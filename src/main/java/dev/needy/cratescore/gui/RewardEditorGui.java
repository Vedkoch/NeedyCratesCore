package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.model.Reward;
import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Admin reward editor: list, add, remove rewards of one crate. */
public final class RewardEditorGui extends PagedGui {
    private final Player player;
    private final Crate crate;
    private final Gui back;

    public RewardEditorGui(NeedyCratesCore plugin, Player player, Crate crate, Gui back) {
        super(plugin);
        this.player = player;
        this.crate = crate;
        this.back = back;
        create(54, Msg.parse(plugin.getConfig().getString("gui.titles.editor", "<dark_gray>Editing: %crate%"), "crate", crate.displayName));
        render();
    }

    @Override
    protected List<Entry> entries() {
        double total = 0;
        for (Reward r : crate.rewards) if (r.usable()) total += r.weight;
        List<Entry> out = new ArrayList<>();
        for (Reward r : new ArrayList<>(crate.rewards)) {
            ItemStack it = r.icon();
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add("<gray>ID: <white>" + r.id + (r.usable() ? "" : " <red>(unusable - nothing to give)"));
            lore.add("<gray>Weight: <yellow>" + r.weight + (total > 0 && r.usable()
                    ? " <gray>(" + String.format(Locale.ROOT, "%.2f%%", r.weight / total * 100.0) + ")" : ""));
            if (!r.commands.isEmpty()) lore.add("<gray>Commands: <white>" + r.commands.size());
            if (r.money > 0) lore.add("<gray>Money: <white>" + r.money);
            if (!r.permission.isBlank()) lore.add("<gray>Requires: <white>" + r.permission);
            if (!r.excludePermission.isBlank()) lore.add("<gray>Excluded by: <white>" + r.excludePermission);
            lore.add("<gray>Announce: " + (r.announce ? "<green>yes" : "<red>no") + "<gray>  Unique: " + (r.unique ? "<green>yes" : "<red>no"));
            lore.add("");
            lore.add("<yellow>Left-click: <gray>edit");
            lore.add("<red>Shift-right-click: <gray>delete");
            Items.addLore(it, lore);
            out.add(new Entry(it, e -> {
                if (e.getClick() == ClickType.SHIFT_RIGHT) {
                    crate.rewards.remove(r);
                    plugin.crates().markDirty();
                    render();
                } else if (e.getClick().isLeftClick()) {
                    new RewardDetailGui(plugin, player, crate, r, this).open(player);
                }
            }));
        }
        return out;
    }

    @Override
    protected void bottom() {
        set(47, Items.simple(Material.HOPPER, "<green>Add item reward",
                "<gray>Pick up an item, then click here", "<gray>with it on your cursor."), e -> {
            ItemStack cur = e.getCursor();
            if (cur == null || cur.getType().isAir()) {
                Msg.send(player, "cursor-empty");
                return;
            }
            Reward r = new Reward(plugin.crates().newRewardId(crate));
            r.item = cur.clone();
            r.weight = 10;
            crate.rewards.add(r);
            plugin.crates().markDirty();
            render();
        });
        set(48, Items.simple(Material.COMMAND_BLOCK, "<green>Add command reward", "<gray>Click, then type the command in chat."), e ->
                plugin.prompts().ask(player, "prompt-command", in -> {
                    if (in != null) {
                        String cmd = in.startsWith("/") ? in.substring(1) : in;
                        if (!plugin.grantor().commandAllowed(cmd)) {
                            Msg.send(player, "command-blocked");
                        } else {
                            Reward r = new Reward(plugin.crates().newRewardId(crate));
                            r.name = "<white>Command Reward";
                            r.iconMaterial = Material.PAPER;
                            r.commands.add(cmd);
                            r.weight = 10;
                            crate.rewards.add(r);
                            plugin.crates().markDirty();
                        }
                    }
                    render();
                    open(player);
                }));
        set(49, Items.nav(plugin, back != null ? "back" : "close"), e -> {
            if (back != null) back.open(player);
            else player.closeInventory();
        });
        set(50, Items.simple(Material.COMPARATOR, "<gold>Duplicate handling: <white>" + crate.duplicateMode,
                "<gray>ALLOW / REROLL / COMPENSATE", "<yellow>Click to cycle"), e -> {
            crate.duplicateMode = crate.duplicateMode.next();
            plugin.crates().markDirty();
            render();
        });
        set(51, Items.simple(Material.JUKEBOX, "<gold>Animation: <white>" + crate.animation,
                "<gray>NONE / ROULETTE / SHUFFLE / SPIRAL", "<yellow>Click to cycle"), e -> {
            crate.animation = crate.animation.next();
            plugin.crates().markDirty();
            render();
        });
    }
}
