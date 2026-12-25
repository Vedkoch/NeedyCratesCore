package dev.needy.cratescore.util;

import dev.needy.cratescore.NeedyCratesCore;
import org.bukkit.entity.Player;

public final class Sounds {
    private Sounds() {}

    public static void play(NeedyCratesCore plugin, Player p, String key) {
        String s = plugin.getConfig().getString("sounds." + key, "");
        if (s == null || s.isBlank() || !p.isOnline()) return;
        try {
            p.playSound(p.getLocation(), s, 1f, 1f);
        } catch (Exception ignored) {
        }
    }
}
