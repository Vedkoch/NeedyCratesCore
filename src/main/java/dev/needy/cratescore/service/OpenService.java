package dev.needy.cratescore.service;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.gui.AnimationGui;
import dev.needy.cratescore.model.AnimationStyle;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.model.Reward;
import dev.needy.cratescore.storage.Storage;
import dev.needy.cratescore.util.Items;
import dev.needy.cratescore.util.Msg;
import dev.needy.cratescore.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Crate opening pipeline.
 *
 * Safety model:
 *  1. one opening per player at a time ("busy" lock)
 *  2. keys are consumed atomically on the main thread BEFORE anything else
 *  3. rewards are rolled immediately; the animation is purely cosmetic
 *  4. rolled rewards are written to a persistent "pending" list before delivery and removed only after
 *     they were delivered, so a disconnect, crash or exception never loses (or double-grants) a reward
 *  5. closing the animation GUI, quitting, or shutting down delivers the reward instantly
 */
public final class OpenService {
    public record Result(Reward reward, boolean duplicate) {}

    public static final class Session {
        public final Player player;
        public final Crate crate;
        public final List<Result> results;
        public boolean done;
        public AnimationGui gui;

        Session(Player player, Crate crate, List<Result> results) {
            this.player = player;
            this.crate = crate;
            this.results = results;
        }
    }

    private final NeedyCratesCore plugin;
    private final Set<UUID> busy = new HashSet<>();
    private final Map<UUID, Session> sessions = new HashMap<>();

    public OpenService(NeedyCratesCore plugin) { this.plugin = plugin; }

    private Storage storage() { return plugin.storage(); }

    // ---- opening -----------------------------------------------------------------------------------------------

    public void tryOpen(Player p, Crate c, boolean multi) {
        UUID id = p.getUniqueId();
        if (!p.hasPermission("needycrates.open") || (!c.permission.isBlank() && !p.hasPermission(c.permission))) {
            Msg.send(p, "no-permission");
            return;
        }
        if (busy.contains(id)) {
            Msg.send(p, "already-opening");
            return;
        }
        if (plugin.crates().eligible(p, c).isEmpty()) {
            Msg.send(p, "no-rewards");
            return;
        }
        int total = plugin.keys().total(p, c);
        if (total <= 0) {
            Msg.send(p, "no-key", "crate", c.displayName);
            Sounds.play(plugin, p, "fail");
            return;
        }
        int amount = (multi && c.multiOpen > 1) ? Math.min(c.multiOpen, total) : 1;
        if (plugin.getConfig().getBoolean("opening.deny-when-inventory-full", true)
                && c.hasItemRewards() && Items.freeSlots(p) < amount) {
            Msg.send(p, "inventory-full");
            Sounds.play(plugin, p, "fail");
            return;
        }

        busy.add(id);
        int taken = 0;
        Session s = null;
        try {
            taken = plugin.keys().consume(p, c, amount);
            if (taken <= 0) {
                busy.remove(id);
                Msg.send(p, "no-key", "crate", c.displayName);
                return;
            }
            s = new Session(p, c, roll(p, c, taken));
            sessions.put(id, s);
            persistPending(s);
            boolean animate = taken == 1 && c.animation != AnimationStyle.NONE
                    && plugin.getConfig().getBoolean("animations.enabled", true);
            if (animate) {
                s.gui = new AnimationGui(plugin, this, s);
                s.gui.open(p);
                s.gui.start();
            } else {
                if (taken > 1) Msg.send(p, "multi-open", "amount", Integer.toString(taken));
                finish(s);
            }
        } catch (Throwable t) {
            plugin.getLogger().log(Level.SEVERE, "Crate opening failed for " + p.getName(), t);
            if (s == null) {
                busy.remove(id);
                if (taken > 0) plugin.keys().give(p, c, taken, c.virtualKeys); // refund
            } else {
                try {
                    finish(s);
                } catch (Throwable ignored) {
                    // pending list still holds the rewards; they are delivered on next join
                }
            }
        }
    }

    /** Admin "give": rolls and delivers rewards immediately without needing keys. */
    public int giveDirect(Player target, Crate c, int amount) {
        if (plugin.crates().eligible(target, c).isEmpty()) return 0;
        Session s = new Session(target, c, roll(target, c, amount));
        persistPending(s);
        finish(s);
        return amount;
    }

    private List<Result> roll(Player p, Crate c, int n) {
        List<Result> out = new ArrayList<>(n);
        Set<String> batch = new HashSet<>();
        for (int i = 0; i < n; i++) {
            List<Reward> pool = plugin.crates().eligible(p, c);
            if (pool.isEmpty()) throw new IllegalStateException("No eligible rewards in crate " + c.id);
            Reward r = CrateManager.pick(pool);
            boolean dup = false;
            if (r.unique && owned(p, c, r, batch)) {
                switch (c.duplicateMode) {
                    case REROLL -> {
                        List<Reward> fresh = new ArrayList<>();
                        for (Reward x : pool) if (!(x.unique && owned(p, c, x, batch))) fresh.add(x);
                        if (fresh.isEmpty()) dup = true;
                        else r = CrateManager.pick(fresh);
                    }
                    case COMPENSATE -> dup = true;
                    case ALLOW -> { }
                }
            }
            if (r.unique && !dup) batch.add(r.id);
            out.add(new Result(r, dup));
        }
        return out;
    }

    private boolean owned(Player p, Crate c, Reward r, Set<String> batch) {
        return batch.contains(r.id) || storage().getInt("won:" + p.getUniqueId() + ":" + c.id + ":" + r.id) > 0;
    }

    // ---- delivery ----------------------------------------------------------------------------------------------

    /** Idempotent: delivers every rolled reward exactly once and releases the player's lock. */
    public void finish(Session s) {
        if (s.done) return;
        s.done = true;
        UUID id = s.player.getUniqueId();
        try {
            for (Result r : s.results) {
                try {
                    complete(s.player, s.crate, r.reward(), r.duplicate());
                    removePending(id, entry(s.crate, r));
                } catch (Exception e) {
                    plugin.getLogger().log(Level.SEVERE, "Reward delivery failed for " + s.player.getName()
                            + " (" + s.crate.id + "/" + r.reward().id + "); it stays pending and is retried on next join", e);
                }
            }
        } finally {
            if (sessions.get(id) == s) {
                sessions.remove(id);
                busy.remove(id);
            }
        }
    }

    private void complete(Player p, Crate c, Reward r, boolean dup) {
        plugin.grantor().grant(p, c, r, dup);
        UUID id = p.getUniqueId();
        storage().incr("st:" + id + ":" + c.id, 1);
        if (!dup) storage().incr("won:" + id + ":" + c.id + ":" + r.id, 1);
        String name = r.displayName();
        if (dup) {
            Msg.send(p, "duplicate-reward", "reward", name);
        } else {
            Msg.send(p, "reward-received", "reward", name, "crate", c.displayName);
            if (r.announce && plugin.getConfig().getBoolean("announcements.enabled", true)) {
                Bukkit.broadcast(Msg.msg("announce", "player", p.getName(), "crate", c.displayName, "reward", name));
            }
        }
    }

    public void onAnimationClose(Player p, AnimationGui gui) {
        Session s = sessions.get(p.getUniqueId());
        if (s != null && s.gui == gui) finish(s);
    }

    public void onQuit(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s != null) finish(s);
    }

    public void shutdown() {
        for (Session s : new ArrayList<>(sessions.values())) {
            try {
                finish(s);
                if (s.gui != null) s.player.closeInventory();
            } catch (Throwable t) {
                plugin.getLogger().log(Level.SEVERE, "Shutdown delivery failed", t);
            }
        }
    }

    /** Delivers rewards left over from a crash / failed delivery. Called shortly after join. */
    public void processPending(Player p) {
        UUID id = p.getUniqueId();
        if (sessions.containsKey(id)) return;
        for (String e : readPending(id)) {
            String[] parts = e.split("\\|");
            try {
                Crate c = plugin.crates().get(parts[0]);
                Reward r = c == null ? null : c.reward(parts[1]);
                if (r != null) complete(p, c, r, parts.length > 2 && parts[2].equals("1"));
                else plugin.getLogger().warning("Dropped pending reward " + e + " (crate/reward no longer exists)");
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Pending reward " + e + " failed for " + p.getName(), ex);
            }
            removePending(id, e);
        }
    }

    // ---- pending list ------------------------------------------------------------------------------------------

    private static String entry(Crate c, Result r) {
        return c.id + "|" + r.reward().id + "|" + (r.duplicate() ? 1 : 0);
    }

    private List<String> readPending(UUID id) {
        String v = storage().get("pend:" + id);
        if (v == null || v.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(v.split(";")));
    }

    private void persistPending(Session s) {
        UUID id = s.player.getUniqueId();
        List<String> l = readPending(id);
        for (Result r : s.results) l.add(entry(s.crate, r));
        storage().set("pend:" + id, String.join(";", l));
    }

    private void removePending(UUID id, String entry) {
        List<String> l = readPending(id);
        l.remove(entry);
        if (l.isEmpty()) storage().remove("pend:" + id);
        else storage().set("pend:" + id, String.join(";", l));
    }
}
