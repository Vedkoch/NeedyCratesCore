package dev.needy.cratescore.gui;

import dev.needy.cratescore.NeedyCratesCore;
import dev.needy.cratescore.util.Msg;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** One-shot chat input used by the editor GUIs. The consumer receives null when the player cancels. */
public final class ChatPrompt implements Listener {
    private final NeedyCratesCore plugin;
    private final Map<UUID, Consumer<String>> pending = new ConcurrentHashMap<>();

    public ChatPrompt(NeedyCratesCore plugin) { this.plugin = plugin; }

    public void ask(Player p, String promptKey, Consumer<String> onInput) {
        pending.put(p.getUniqueId(), onInput);
        p.closeInventory();
        Msg.send(p, promptKey);
        Msg.send(p, "prompt-cancel");
    }

    public void clear() { pending.clear(); }

    public void clear(UUID id) { pending.remove(id); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Consumer<String> c = pending.remove(e.getPlayer().getUniqueId());
        if (c == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (text.equalsIgnoreCase("cancel")) {
                Msg.send(p, "prompt-cancelled");
                c.accept(null);
            } else {
                c.accept(text);
            }
        });
    }
}
