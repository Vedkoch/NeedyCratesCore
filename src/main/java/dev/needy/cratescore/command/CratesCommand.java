package dev.needy.cratescore.command;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.gui.BrowserGui;
import dev.needy.cratescore.gui.ManageGui;
import dev.needy.cratescore.gui.PreviewGui;
import dev.needy.cratescore.gui.RewardEditorGui;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.service.CrateManager;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CratesCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = List.of("givekey", "give", "create", "delete", "setlocation",
            "removelocation", "reload", "preview", "editor", "stats", "help");

    private final NeedyCratesCore plugin;

    public CratesCommand(NeedyCratesCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            if (!(s instanceof Player p)) {
                help(s);
                return true;
            }
            if (!p.hasPermission("needycrates.use")) {
                Msg.send(s, "no-permission");
                return true;
            }
            new BrowserGui(plugin, p).open(p);
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "givekey" -> givekey(s, a);
            case "give" -> give(s, a);
            case "create" -> create(s, a);
            case "delete" -> delete(s, a);
            case "setlocation" -> setLocation(s, a);
            case "removelocation" -> removeLocation(s);
            case "reload" -> {
                if (admin(s)) {
                    plugin.reloadAll();
                    Msg.send(s, "reloaded");
                }
            }
            case "preview" -> preview(s, a);
            case "editor" -> editor(s, a);
            case "stats" -> stats(s, a);
            default -> help(s);
        }
        return true;
    }

    private void help(CommandSender s) {
        s.sendMessage(Msg.parse("<gold><bold>Needy CratesCore"));
        String[] lines = {
                "/crates <gray>- browse crates",
                "/crates preview <crate> [player] <gray>- preview rewards",
                "/crates stats [player] <gray>- crate statistics",
                "/crates givekey <player|all> <crate> [amount] [physical|virtual] <gray>- admin",
                "/crates give <player> <crate> [amount] <gray>- grant rewards directly (admin)",
                "/crates create <id> [display name] <gray>- admin",
                "/crates delete <id> [confirm] <gray>- admin",
                "/crates setlocation <crate> / removelocation <gray>- look at a block (admin)",
                "/crates editor [crate] <gray>- management & reward editor (admin)",
                "/crates reload <gray>- admin"};
        for (String l : lines) s.sendMessage(Msg.parse("<yellow>" + l));
    }

    private boolean admin(CommandSender s) {
        if (s.hasPermission("needycrates.admin")) return true;
        Msg.send(s, "no-permission");
        return false;
    }

    private Crate crate(CommandSender s, String id) {
        Crate c = plugin.crates().get(id);
        if (c == null) Msg.send(s, "unknown-crate", "crate", id);
        return c;
    }

    private int parse(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private void givekey(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length < 3) {
            Msg.send(s, "usage", "usage", "/crates givekey <player|all> <crate> [amount] [physical|virtual]");
            return;
        }
        Crate c = crate(s, a[2]);
        if (c == null) return;
        int amount = a.length > 3 ? parse(a[3], -1) : 1;
        if (amount < 1 || amount > 2000) {
            Msg.send(s, "invalid-number");
            return;
        }
        boolean virtual = a.length > 4 && a[4].equalsIgnoreCase("virtual");
        if (virtual && (!c.virtualKeys || !plugin.getConfig().getBoolean("keys.virtual-enabled", true))) {
            Msg.send(s, "virtual-disabled");
            return;
        }
        List<Player> targets = new ArrayList<>();
        if (a[1].equalsIgnoreCase("all")) {
            targets.addAll(Bukkit.getOnlinePlayers());
        } else {
            Player t = Bukkit.getPlayerExact(a[1]);
            if (t == null) {
                Msg.send(s, "unknown-player", "player", a[1]);
                return;
            }
            targets.add(t);
        }
        for (Player t : targets) {
            plugin.keys().give(t, c, amount, virtual);
            Msg.send(t, "key-received", "amount", Integer.toString(amount), "crate", c.displayName);
        }
        Msg.send(s, "key-given", "amount", Integer.toString(amount), "crate", c.displayName,
                "type", virtual ? "virtual" : "physical", "player", targets.size() == 1 ? targets.get(0).getName() : targets.size() + " players");
    }

    private void give(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length < 3) {
            Msg.send(s, "usage", "usage", "/crates give <player> <crate> [amount]");
            return;
        }
        Player t = Bukkit.getPlayerExact(a[1]);
        if (t == null) {
            Msg.send(s, "unknown-player", "player", a[1]);
            return;
        }
        Crate c = crate(s, a[2]);
        if (c == null) return;
        int amount = a.length > 3 ? parse(a[3], -1) : 1;
        if (amount < 1 || amount > 100) {
            Msg.send(s, "invalid-number");
            return;
        }
        int n = plugin.opener().giveDirect(t, c, amount);
        if (n == 0) Msg.send(s, "no-rewards");
        else Msg.send(s, "crate-given", "amount", Integer.toString(n), "crate", c.displayName, "player", t.getName());
    }

    private void create(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length < 2) {
            Msg.send(s, "usage", "usage", "/crates create <id> [display name]");
            return;
        }
        String id = a[1].toLowerCase(Locale.ROOT);
        if (!CrateManager.ID.matcher(id).matches()) {
            Msg.send(s, "invalid-id");
            return;
        }
        if (plugin.crates().get(id) != null) {
            Msg.send(s, "id-exists");
            return;
        }
        String name = a.length > 2 ? String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)) : null;
        Crate c = plugin.crates().create(id, name);
        Msg.send(s, "crate-created", "crate", c.displayName);
    }

    private void delete(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length < 2) {
            Msg.send(s, "usage", "usage", "/crates delete <id> [confirm]");
            return;
        }
        Crate c = crate(s, a[1]);
        if (c == null) return;
        if (a.length < 3 || !a[2].equalsIgnoreCase("confirm")) {
            Msg.send(s, "delete-confirm", "crate", c.id);
            return;
        }
        String name = c.displayName;
        plugin.crates().delete(c);
        Msg.send(s, "crate-deleted", "crate", name);
    }

    private Block target(CommandSender s) {
        if (!(s instanceof Player p)) {
            Msg.send(s, "player-only");
            return null;
        }
        Block b = p.getTargetBlockExact(6);
        if (b == null || b.getType().isAir()) {
            Msg.send(s, "look-at-block");
            return null;
        }
        return b;
    }

    private void setLocation(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length < 2) {
            Msg.send(s, "usage", "usage", "/crates setlocation <crate>");
            return;
        }
        Crate c = crate(s, a[1]);
        if (c == null) return;
        Block b = target(s);
        if (b == null) return;
        Crate owner = plugin.crates().addLocation(c, b);
        if (owner != null) Msg.send(s, "location-taken", "crate", owner.displayName);
        else Msg.send(s, "location-set", "crate", c.displayName);
    }

    private void removeLocation(CommandSender s) {
        if (!admin(s)) return;
        Block b = target(s);
        if (b == null) return;
        Msg.send(s, plugin.crates().removeLocation(b) ? "location-removed" : "not-a-crate");
    }

    private void preview(CommandSender s, String[] a) {
        if (a.length < 2) {
            Msg.send(s, "usage", "usage", "/crates preview <crate> [player]");
            return;
        }
        Crate c = crate(s, a[1]);
        if (c == null) return;
        Player target;
        if (a.length > 2) {
            if (!admin(s)) return;
            target = Bukkit.getPlayerExact(a[2]);
            if (target == null) {
                Msg.send(s, "unknown-player", "player", a[2]);
                return;
            }
        } else if (s instanceof Player p) {
            if (!p.hasPermission("needycrates.preview")) {
                Msg.send(s, "no-permission");
                return;
            }
            target = p;
        } else {
            Msg.send(s, "player-only");
            return;
        }
        new PreviewGui(plugin, target, c, null).open(target);
    }

    private void editor(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (!(s instanceof Player p)) {
            Msg.send(s, "player-only");
            return;
        }
        if (a.length > 1) {
            Crate c = crate(s, a[1]);
            if (c == null) return;
            new RewardEditorGui(plugin, p, c, null).open(p);
        } else {
            new ManageGui(plugin, p).open(p);
        }
    }

    private void stats(CommandSender s, String[] a) {
        OfflinePlayer target;
        if (a.length > 1) {
            if (!s.hasPermission("needycrates.stats.others")) {
                Msg.send(s, "no-permission");
                return;
            }
            target = Bukkit.getOfflinePlayerIfCached(a[1]);
            if (target == null) {
                Msg.send(s, "unknown-player", "player", a[1]);
                return;
            }
        } else if (s instanceof Player p) {
            if (!p.hasPermission("needycrates.use")) {
                Msg.send(s, "no-permission");
                return;
            }
            target = p;
        } else {
            Msg.send(s, "player-only");
            return;
        }
        String name = target.getName() == null ? target.getUniqueId().toString() : target.getName();
        s.sendMessage(Msg.msg("stats-header", "player", name));
        for (Crate c : plugin.crates().all()) {
            int opens = plugin.storage().getInt("st:" + target.getUniqueId() + ":" + c.id);
            int keys = target.getPlayer() != null ? plugin.keys().total(target.getPlayer(), c)
                    : plugin.keys().virtual(target.getUniqueId(), c.id);
            s.sendMessage(Msg.parse(Msg.raw("stats-line"), "crate", Msg.plain(Msg.parse(c.displayName)),
                    "opens", Integer.toString(opens), "keys", Integer.toString(keys)));
        }
    }

    // ---- tab completion ----------------------------------------------------------------------------------------

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String sub : SUBS) if (allowed(s, sub)) out.add(sub);
        } else {
            String sub = a[0].toLowerCase(Locale.ROOT);
            boolean crateArg = switch (sub) {
                case "givekey", "give" -> a.length == 3;
                case "create" -> false;
                case "delete", "setlocation", "preview", "editor" -> a.length == 2;
                default -> false;
            };
            if (crateArg) out.addAll(plugin.crates().ids());
            else if ((sub.equals("givekey") || sub.equals("give") || sub.equals("stats")) && a.length == 2) {
                for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                if (sub.equals("givekey")) out.add("all");
            } else if (sub.equals("givekey") && a.length == 5) {
                out.add("physical");
                out.add("virtual");
            } else if (sub.equals("delete") && a.length == 3) {
                out.add("confirm");
            }
        }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    private boolean allowed(CommandSender s, String sub) {
        return switch (sub) {
            case "preview", "stats", "help" -> true;
            default -> s.hasPermission("needycrates.admin");
        };
    }
}
