package dev.portfolio.dailykit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class DailyKitPlugin extends JavaPlugin {

    private CooldownManager cooldownManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.cooldownManager = new CooldownManager(this);

        if (getCommand("daily") != null) {
            getCommand("daily").setExecutor(new DailyExecutor());
        }
        if (getCommand("kit") != null) {
            getCommand("kit").setExecutor(new KitExecutor());
        }
        if (getCommand("dailykit") != null) {
            getCommand("dailykit").setExecutor(new AdminExecutor());
        }
        getLogger().info("DailyKitDemo включён.");
    }

    private Component msg(String key, String... replacements) {
        String prefix = getConfig().getString("messages.prefix", "");
        String body = getConfig().getString("messages." + key, key);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            body = body.replace(replacements[i], replacements[i + 1]);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + body);
    }

    private void giveConfiguredItems(Player player, List<String> entries) {
        for (String entry : entries) {
            String[] parts = entry.split(":");
            Material material = Material.matchMaterial(parts[0].trim());
            if (material == null) {
                getLogger().warning("Неизвестный материал в config.yml: " + entry);
                continue;
            }
            int amount = 1;
            if (parts.length > 1) {
                try {
                    amount = Math.max(1, Integer.parseInt(parts[1].trim()));
                } catch (NumberFormatException ignored) {
                    amount = 1;
                }
            }
            ItemStack stack = new ItemStack(material, amount);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
    }

    private class DailyExecutor implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(msg("only-players"));
                return true;
            }
            long cooldownHours = getConfig().getLong("daily.cooldown-hours", 24L);
            long cooldownMillis = cooldownHours * 3600L * 1000L;
            long remaining = cooldownManager.getRemainingMillis(player.getUniqueId(), "daily", cooldownMillis);

            if (remaining > 0) {
                player.sendMessage(msg("cooldown", "{time}", CooldownManager.formatDuration(remaining)));
                return true;
            }

            giveConfiguredItems(player, getConfig().getStringList("daily.items"));
            cooldownManager.setUsedNow(player.getUniqueId(), "daily");
            player.sendMessage(msg("daily-received"));
            return true;
        }
    }

    private class KitExecutor implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(msg("only-players"));
                return true;
            }
            ConfigurationSection kitsSection = getConfig().getConfigurationSection("kits");
            if (kitsSection == null || kitsSection.getKeys(false).isEmpty()) {
                player.sendMessage(msg("kit-not-found", "{kit}", "-", "{list}", "нет"));
                return true;
            }

            Set<String> available = kitsSection.getKeys(false);
            String kitName = args.length > 0 ? args[0].toLowerCase() : "starter";
            if (!kitsSection.isConfigurationSection(kitName)) {
                player.sendMessage(msg("kit-not-found", "{kit}", kitName, "{list}", String.join(", ", available)));
                return true;
            }

            long cooldownHours = kitsSection.getLong(kitName + ".cooldown-hours", 12L);
            long cooldownMillis = cooldownHours * 3600L * 1000L;
            String key = "kit_" + kitName;
            long remaining = cooldownManager.getRemainingMillis(player.getUniqueId(), key, cooldownMillis);
            if (remaining > 0) {
                player.sendMessage(msg("cooldown", "{time}", CooldownManager.formatDuration(remaining)));
                return true;
            }

            giveConfiguredItems(player, kitsSection.getStringList(kitName + ".items"));
            cooldownManager.setUsedNow(player.getUniqueId(), key);
            player.sendMessage(msg("kit-received", "{kit}", kitName));
            return true;
        }
    }

    private class AdminExecutor implements CommandExecutor {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!sender.hasPermission("dailykit.admin")) {
                sender.sendMessage(msg("no-permission"));
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                cooldownManager.load();
                sender.sendMessage(msg("reloaded"));
                return true;
            }
            sender.sendMessage("Использование: /dailykit reload");
            return true;
        }
    }
}
