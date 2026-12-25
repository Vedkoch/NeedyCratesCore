package dev.needy.cratescore.storage;

import dev.needy.cratescore.NeedyCratesCore;
import org.bukkit.configuration.ConfigurationSection;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Write-behind key/value store. All reads hit an in-memory cache (loaded at startup);
 * every write is persisted asynchronously on a single IO thread, so the main thread never blocks on disk/DB.
 *
 * Key layout:
 *   vk:&lt;uuid&gt;:&lt;crate&gt;          virtual key balance
 *   st:&lt;uuid&gt;:&lt;crate&gt;          crates opened (stats)
 *   won:&lt;uuid&gt;:&lt;crate&gt;:&lt;rw&gt;  times a reward was won (unique/duplicate tracking)
 *   pend:&lt;uuid&gt;                 rewards rolled but not yet delivered (crash/disconnect safety)
 *   used:&lt;token&gt;                physical key tokens that were already redeemed (anti key-duplication)
 */
public final class Storage {
    public interface Backend {
        Map<String, String> loadAll() throws Exception;
        void put(String k, String v) throws Exception;
        void delete(String k) throws Exception;
        default void flush() throws Exception {}
        void close();
    }

    private final NeedyCratesCore plugin;
    private final Backend backend;
    private final Map<String, String> cache = new ConcurrentHashMap<>();
    private final ScheduledThreadPoolExecutor io = new ScheduledThreadPoolExecutor(1, r -> new Thread(r, "NeedyCratesCore-IO"));
    private final AtomicBoolean flushScheduled = new AtomicBoolean();

    private Storage(NeedyCratesCore plugin, Backend backend) throws Exception {
        this.plugin = plugin;
        this.backend = backend;
        cache.putAll(backend.loadAll());
    }

    public static Storage create(NeedyCratesCore plugin) throws Exception {
        String type = plugin.getConfig().getString("storage.type", "YAML").trim().toUpperCase();
        File dir = plugin.getDataFolder();
        dir.mkdirs();
        Backend b;
        switch (type) {
            case "SQLITE" -> {
                File f = new File(dir, plugin.getConfig().getString("storage.sqlite-file", "data.db"));
                b = new JdbcBackend("org.sqlite.JDBC", "jdbc:sqlite:" + f.getAbsolutePath(), null, null, "ncc_kv");
            }
            case "MYSQL" -> {
                ConfigurationSection m = plugin.getConfig().getConfigurationSection("storage.mysql");
                if (m == null) throw new IllegalStateException("storage.mysql section missing");
                String table = m.getString("table", "ncc_kv");
                if (!Pattern.matches("[A-Za-z0-9_]+", table)) throw new IllegalStateException("Invalid MySQL table name");
                String url = "jdbc:mysql://" + m.getString("host", "localhost") + ":" + m.getInt("port", 3306) + "/"
                        + m.getString("database", "needycrates") + "?useSSL=" + m.getBoolean("use-ssl", false)
                        + "&autoReconnect=true&characterEncoding=utf8";
                b = new JdbcBackend("com.mysql.cj.jdbc.Driver", url, m.getString("username", "root"), m.getString("password", ""), table);
            }
            default -> b = new YamlBackend(new File(dir, "data.yml"));
        }
        plugin.getLogger().info("Storage backend: " + (type.equals("SQLITE") || type.equals("MYSQL") ? type : "YAML"));
        return new Storage(plugin, b);
    }

    public String get(String k) { return cache.get(k); }

    public boolean has(String k) { return cache.containsKey(k); }

    public int getInt(String k) {
        String v = cache.get(k);
        if (v == null) return 0;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public synchronized int incr(String k, int delta) {
        int n = Math.max(0, getInt(k) + delta);
        set(k, Integer.toString(n));
        return n;
    }

    public void set(String k, String v) {
        cache.put(k, v);
        async(() -> backend.put(k, v));
        scheduleFlush();
    }

    public void remove(String k) {
        if (cache.remove(k) == null) return;
        async(() -> backend.delete(k));
        scheduleFlush();
    }

    private interface IoTask { void run() throws Exception; }

    private void async(IoTask t) {
        if (io.isShutdown()) return;
        io.execute(() -> {
            try {
                t.run();
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Storage write failed", e);
            }
        });
    }

    private void scheduleFlush() {
        if (io.isShutdown()) return;
        if (flushScheduled.compareAndSet(false, true)) {
            io.schedule(() -> {
                flushScheduled.set(false);
                try {
                    backend.flush();
                } catch (Exception e) {
                    plugin.getLogger().log(Level.SEVERE, "Storage flush failed", e);
                }
            }, 1, TimeUnit.SECONDS);
        }
    }

    public void close() {
        io.shutdown();
        try {
            io.awaitTermination(15, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        try {
            backend.flush();
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Final storage flush failed", e);
        }
        backend.close();
    }
}
