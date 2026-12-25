package dev.needy.cratescore;

import dev.needy.cratescore.command.CratesCommand;
import dev.needy.cratescore.gui.ChatPrompt;
import dev.needy.cratescore.gui.Gui;
import dev.needy.cratescore.listener.CrateListener;
import dev.needy.cratescore.listener.GuiListener;
import dev.needy.cratescore.service.CrateManager;
import dev.needy.cratescore.service.KeyManager;
import dev.needy.cratescore.service.OpenService;
import dev.needy.cratescore.service.RewardGrantor;
import dev.needy.cratescore.service.VaultHook;
import dev.needy.cratescore.storage.Storage;
import dev.needy.cratescore.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.logging.Level;

/**
 * Needy CratesCore - a fully standalone crate plugin.
 * Hard dependencies: none. Optional: Vault (economy rewards), detected at runtime.
 */
public final class NeedyCratesCore extends JavaPlugin {
    private Storage storage;
    private CrateManager crates;
    private KeyManager keys;
    private RewardGrantor grantor;
    private OpenService opener;
    private ChatPrompt prompts;
    private VaultHook vault;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "crates.yml").exists()) saveResource("crates.yml", false);
        Msg.init(this);

        try {
            storage = Storage.create(this);
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Could not initialise storage - disabling plugin", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        vault = new VaultHook();
        crates = new CrateManager(this);
        keys = new KeyManager(this);
        grantor = new RewardGrantor(this);
        opener = new OpenService(this);
        prompts = new ChatPrompt(this);
        crates.load();

        Bukkit.getPluginManager().registerEvents(new CrateListener(this), this);
        Bukkit.getPluginManager().registerEvents(new GuiListener(this), this);
        Bukkit.getPluginManager().registerEvents(prompts, this);

        PluginCommand cmd = getCommand("crates");
        if (cmd != null) {
            CratesCommand handler = new CratesCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        // /reload safety: deliver anything pending for players that are already online
        for (Player p : Bukkit.getOnlinePlayers()) {
            Bukkit.getScheduler().runTaskLater(this, () -> opener.processPending(p), 20L);
        }
    }

    @Override
    public void onDisable() {
        if (opener != null) opener.shutdown();
        if (prompts != null) prompts.clear();
        if (crates != null) crates.saveNow();
        if (storage != null) storage.close();
    }

    public void reloadAll() {
        reloadConfig();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Gui) p.closeInventory();
        }
        crates.load();
    }

    public Storage storage() { return storage; }
    public CrateManager crates() { return crates; }
    public KeyManager keys() { return keys; }
    public RewardGrantor grantor() { return grantor; }
    public OpenService opener() { return opener; }
    public ChatPrompt prompts() { return prompts; }
    public VaultHook vault() { return vault; }
}
