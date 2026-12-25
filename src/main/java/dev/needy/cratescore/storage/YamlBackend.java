package dev.needy.cratescore.storage;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class YamlBackend implements Storage.Backend {
    private final File file;
    private final Map<String, String> data = new ConcurrentHashMap<>();

    YamlBackend(File file) { this.file = file; }

    @Override
    public Map<String, String> loadAll() {
        Map<String, String> out = new HashMap<>();
        if (file.exists()) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection s = y.getConfigurationSection("data");
            if (s != null) {
                for (String k : s.getKeys(false)) {
                    String v = s.getString(k);
                    if (v != null) out.put(k, v);
                }
            }
        }
        data.putAll(out);
        return out;
    }

    @Override
    public void put(String k, String v) { data.put(k, v); }

    @Override
    public void delete(String k) { data.remove(k); }

    @Override
    public synchronized void flush() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<String, String> e : data.entrySet()) y.set("data." + e.getKey(), e.getValue());
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        y.save(tmp);
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception atomicUnsupported) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Override
    public void close() {}
}
