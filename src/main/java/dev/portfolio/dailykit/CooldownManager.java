package dev.portfolio.dailykit;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class CooldownManager {

    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration data;

    public CooldownManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "cooldowns.yml");
        load();
    }

    public void load() {
        if (!file.exists()) {
            plugin.getDataFolder().mkdirs();
            try {
                file.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Не удалось создать cooldowns.yml: " + e.getMessage());
            }
        }
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public long getRemainingMillis(UUID playerId, String key, long cooldownMillis) {
        String path = playerId + "." + key;
        long lastUsed = data.getLong(path, 0L);
        if (lastUsed == 0L) {
            return 0L;
        }
        long elapsed = System.currentTimeMillis() - lastUsed;
        return Math.max(0L, cooldownMillis - elapsed);
    }

    public void setUsedNow(UUID playerId, String key) {
        data.set(playerId + "." + key, System.currentTimeMillis());
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить cooldowns.yml: " + e.getMessage());
        }
    }

    public static String formatDuration(long millis) {
        long totalSeconds = Math.max(1L, millis / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) {
            return String.format("%d ч %d мин", hours, minutes);
        }
        if (minutes > 0) {
            return String.format("%d мин %d сек", minutes, seconds);
        }
        return String.format("%d сек", seconds);
    }
}
