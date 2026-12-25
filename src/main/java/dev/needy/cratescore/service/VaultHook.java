package dev.needy.cratescore.service;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;

/** Optional Vault economy integration via reflection - no compile-time dependency on Vault. */
public final class VaultHook {
    private Object economy;
    private Method deposit;
    private boolean tried;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void ensure() {
        if (economy != null || tried && !Bukkit.getPluginManager().isPluginEnabled("Vault")) return;
        tried = true;
        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) return;
        try {
            Class<?> cls = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider rsp = Bukkit.getServicesManager().getRegistration((Class) cls);
            if (rsp == null) return;
            economy = rsp.getProvider();
            deposit = cls.getMethod("depositPlayer", OfflinePlayer.class, double.class);
        } catch (Exception ignored) {
        }
    }

    public boolean available() {
        ensure();
        return economy != null;
    }

    public boolean deposit(OfflinePlayer p, double amount) {
        ensure();
        if (economy == null || deposit == null || amount <= 0) return false;
        try {
            deposit.invoke(economy, p, amount);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
