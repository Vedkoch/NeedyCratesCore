package dev.needy.cratescore.service;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.model.AnimationStyle;
import dev.needy.cratescore.model.Crate;
import dev.needy.cratescore.model.DuplicateMode;
import dev.needy.cratescore.model.Reward;
import dev.needy.cratescore.util.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.regex.Pattern;

/** Loads/saves crates.yml, owns the crate registry and crate block locations. */
public final class CrateManager {
    public static final Pattern ID = Pattern.compile("[a-z0-9_-]+");

    private final NeedyCratesCore plugin;
    private final File file;
    private final Map<String, Crate> crates = new LinkedHashMap<>();
    private final Map<String, String> locationIndex = new HashMap<>();
    private boolean saveQueued;

    public CrateManager(NeedyCratesCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crates.yml");
    }

    // ---- loading -----------------------------------------------------------------------------------------------

    public void load() {
        crates.clear();
        locationIndex.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = y.getConfigurationSection("crates");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            if (!ID.matcher(id).matches()) {
                plugin.getLogger().warning("Skipping crate with invalid id '" + id + "' (use a-z, 0-9, _ and -)");
                continue;
            }
            try {
                parseCrate(id, s);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load crate " + id, e);
            }
        }
        plugin.getLogger().info("Loaded " + crates.size() + " crate(s).");
    }

    private void parseCrate(String id, ConfigurationSection s) {
        Crate c = new Crate(id);
        c.displayName = s.getString("display-name", "<white>" + id);
        c.icon = Items.material(s.getString("icon"), Material.CHEST);
        c.animation = AnimationStyle.parse(s.getString("animation"), AnimationStyle.ROULETTE);
        DuplicateMode def = DuplicateMode.parse(plugin.getConfig().getString("opening.default-duplicate-handling"), DuplicateMode.ALLOW);
        c.duplicateMode = DuplicateMode.parse(s.getString("duplicate-handling"), def);
        c.multiOpen = Math.max(1, s.getInt("multi-open", 1));
        c.virtualKeys = s.getBoolean("virtual-keys", true);
        c.permission = s.getString("permission", "");
        ConfigurationSection k = s.getConfigurationSection("key");
        if (k != null) {
            c.keyMaterial = Items.material(k.getString("material"), Material.TRIPWIRE_HOOK);
            c.keyName = k.getString("name");
            c.keyLore = new ArrayList<>(k.getStringList("lore"));
            c.keyGlow = k.getBoolean("glow", true);
        }
        ConfigurationSection rs = s.getConfigurationSection("rewards");
        if (rs != null) {
            for (String rid : rs.getKeys(false)) {
                ConfigurationSection r = rs.getConfigurationSection(rid);
                if (r != null) parseReward(c, rid, r);
            }
        }
        for (String loc : s.getStringList("locations")) {
            if (locationIndex.containsKey(loc)) {
                plugin.getLogger().warning("Location " + loc + " is used by two crates; keeping " + locationIndex.get(loc));
                continue;
            }
            c.locations.add(loc);
            locationIndex.put(loc, id);
        }
        crates.put(id, c);
    }

    private void parseReward(Crate c, String rid, ConfigurationSection s) {
        if (!ID.matcher(rid).matches()) {
            plugin.getLogger().warning("Skipping reward with invalid id '" + rid + "' in crate " + c.id);
            return;
        }
        Reward r = new Reward(rid);
        r.weight = s.getDouble("weight", 1.0);
        r.name = s.getString("name");
        r.iconMaterial = Items.material(s.getString("icon"), Material.PAPER);
        if (s.isItemStack("item")) {
            r.item = s.getItemStack("item");
        } else if (s.isConfigurationSection("item")) {
            r.item = Items.fromSection(s.getConfigurationSection("item"));
        }
        if (s.contains("item") && (r.item == null || r.item.getType().isAir())) {
            plugin.getLogger().warning("Invalid item in " + c.id + "/" + rid);
            r.item = null;
        }
        for (String cmd : s.getStringList("commands")) {
            if (plugin.grantor().commandAllowed(cmd)) r.commands.add(cmd);
            else plugin.getLogger().warning("Rejected command in " + c.id + "/" + rid + ": " + cmd);
        }
        for (String cmd : s.getStringList("duplicate-commands")) {
            if (plugin.grantor().commandAllowed(cmd)) r.duplicateCommands.add(cmd);
            else plugin.getLogger().warning("Rejected duplicate-command in " + c.id + "/" + rid + ": " + cmd);
        }
        r.money = Math.max(0, s.getDouble("money", 0));
        r.duplicateMoney = Math.max(0, s.getDouble("duplicate-money", 0));
        r.permission = s.getString("permission", "");
        r.excludePermission = s.getString("exclude-permission", "");
        r.announce = s.getBoolean("announce", false);
        r.unique = s.getBoolean("unique", false);
        if (r.weight <= 0) plugin.getLogger().warning("Reward " + c.id + "/" + rid + " has weight <= 0 and can never drop");
        if (!r.usable() && r.weight > 0) plugin.getLogger().warning("Reward " + c.id + "/" + rid + " has no item, command or money");
        c.rewards.add(r);
    }

    // ---- saving ------------------------------------------------------------------------------------------------

    private YamlConfiguration snapshot() {
        YamlConfiguration y = new YamlConfiguration();
        for (Crate c : crates.values()) {
            String p = "crates." + c.id + ".";
            y.set(p + "display-name", c.displayName);
            y.set(p + "icon", c.icon.name());
            y.set(p + "animation", c.animation.name());
            y.set(p + "multi-open", c.multiOpen);
            y.set(p + "virtual-keys", c.virtualKeys);
            y.set(p + "duplicate-handling", c.duplicateMode.name());
            y.set(p + "permission", c.permission);
            y.set(p + "key.material", c.keyMaterial.name());
            y.set(p + "key.name", c.keyName);
            y.set(p + "key.lore", c.keyLore);
            y.set(p + "key.glow", c.keyGlow);
            y.set(p + "locations", new ArrayList<>(c.locations));
            for (Reward r : c.rewards) {
                String rp = p + "rewards." + r.id + ".";
                y.set(rp + "weight", r.weight);
                y.set(rp + "name", r.name);
                y.set(rp + "icon", r.iconMaterial.name());
                if (r.item != null) y.set(rp + "item", r.item);
                y.set(rp + "commands", r.commands);
                y.set(rp + "money", r.money);
                y.set(rp + "permission", r.permission);
                y.set(rp + "exclude-permission", r.excludePermission);
                y.set(rp + "announce", r.announce);
                y.set(rp + "unique", r.unique);
                y.set(rp + "duplicate-commands", r.duplicateCommands);
                y.set(rp + "duplicate-money", r.duplicateMoney);
            }
        }
        return y;
    }

    /** Debounced async save; safe to call after every edit. */
    public void markDirty() {
        if (saveQueued) return;
        saveQueued = true;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            saveQueued = false;
            String data = snapshot().saveToString();
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(data));
        }, 40L);
    }

    public void saveNow() {
        write(snapshot().saveToString());
    }

    private synchronized void write(String data) {
        try {
            File tmp = new File(file.getParentFile(), "crates.yml.tmp");
            Files.writeString(tmp.toPath(), data, StandardCharsets.UTF_8);
            Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save crates.yml", e);
        }
    }

    // ---- registry ----------------------------------------------------------------------------------------------

    public Crate get(String id) { return id == null ? null : crates.get(id.toLowerCase(Locale.ROOT)); }

    public Collection<Crate> all() { return crates.values(); }

    public List<String> ids() { return new ArrayList<>(crates.keySet()); }

    public Crate create(String id, String displayName) {
        Crate c = new Crate(id);
        if (displayName != null && !displayName.isBlank()) c.displayName = displayName;
        crates.put(id, c);
        markDirty();
        return c;
    }

    public void delete(Crate c) {
        for (String loc : c.locations) locationIndex.remove(loc);
        crates.remove(c.id);
        markDirty();
    }

    public String newRewardId(Crate c) {
        int i = c.rewards.size() + 1;
        while (c.reward("r" + i) != null) i++;
        return "r" + i;
    }

    // ---- locations ---------------------------------------------------------------------------------------------

    private static String key(Block b) {
        return b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ();
    }

    public Crate at(Block b) {
        String id = locationIndex.get(key(b));
        return id == null ? null : crates.get(id);
    }

    /** Returns the crate that already owns the block, or null when the location was added. */
    public Crate addLocation(Crate c, Block b) {
        String k = key(b);
        String owner = locationIndex.get(k);
        if (owner != null) return crates.get(owner);
        c.locations.add(k);
        locationIndex.put(k, c.id);
        markDirty();
        return null;
    }

    public boolean removeLocation(Block b) {
        String k = key(b);
        String owner = locationIndex.remove(k);
        if (owner == null) return false;
        Crate c = crates.get(owner);
        if (c != null) c.locations.remove(k);
        markDirty();
        return true;
    }

    // ---- reward selection --------------------------------------------------------------------------------------

    public List<Reward> eligible(Player p, Crate c) {
        List<Reward> out = new ArrayList<>();
        for (Reward r : c.rewards) {
            if (!r.usable()) continue;
            if (!r.permission.isBlank() && !p.hasPermission(r.permission)) continue;
            if (!r.excludePermission.isBlank() && p.hasPermission(r.excludePermission)) continue;
            out.add(r);
        }
        return out;
    }

    public static Reward pick(List<Reward> pool) {
        double total = 0;
        for (Reward r : pool) total += r.weight;
        double x = ThreadLocalRandom.current().nextDouble() * total;
        for (Reward r : pool) {
            x -= r.weight;
            if (x < 0) return r;
        }
        return pool.get(pool.size() - 1);
    }
}
