package dev.needy.cratescore.util;

import dev.needy.cratescore.NeedyCratesCore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;

/** MiniMessage helpers. Messages are read live from config.yml so /crates reload applies instantly. */
public final class Msg {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static NeedyCratesCore plugin;

    private Msg() {}

    public static void init(NeedyCratesCore p) { plugin = p; }

    public static String raw(String key) {
        String s = plugin.getConfig().getString("messages." + key);
        return s == null ? "<red>Missing message: " + key : s;
    }

    /** Replaces %key% placeholders given as key,value pairs. */
    public static String fill(String s, String... kv) {
        if (s == null) return "";
        for (int i = 0; i + 1 < kv.length; i += 2) {
            s = s.replace("%" + kv[i] + "%", kv[i + 1] == null ? "" : kv[i + 1]);
        }
        return s;
    }

    public static Component parse(String s, String... kv) {
        return MM.deserialize(fill(s, kv));
    }

    /** For item names/lore: italics off unless explicitly requested. */
    public static Component item(String s, String... kv) {
        return parse(s, kv).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component msg(String key, String... kv) {
        return parse(plugin.getConfig().getString("messages.prefix", "") + raw(key), kv);
    }

    public static void send(CommandSender to, String key, String... kv) {
        to.sendMessage(msg(key, kv));
    }

    public static String serialize(Component c) { return MM.serialize(c); }

    public static String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }
}
