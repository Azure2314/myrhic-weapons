package com.elementalmythics.data;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DataStore {
    private final ElementalMythicsPlugin plugin;
    private final File file;
    private YamlConfiguration data;

    public DataStore(ElementalMythicsPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        load();
    }

    private void load() {
        data = YamlConfiguration.loadConfiguration(file);
    }

    public synchronized void save() {
        try {
            data.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save data.yml: " + exception.getMessage());
        }
    }

    public synchronized boolean isClaimed(WeaponType type) {
        return data.getBoolean("claimed." + type.id() + ".claimed", false);
    }

    public synchronized UUID claimOwner(WeaponType type) {
        String raw = data.getString("claimed." + type.id() + ".owner");
        if (raw == null) return null;
        try { return UUID.fromString(raw); } catch (IllegalArgumentException ignored) { return null; }
    }

    public synchronized void claim(WeaponType type, UUID owner) {
        data.set("claimed." + type.id() + ".claimed", true);
        data.set("claimed." + type.id() + ".owner", owner.toString());
        save();
    }

    public synchronized boolean isTrusted(UUID owner, UUID target) {
        return data.getStringList("trust." + owner).contains(target.toString());
    }

    public synchronized boolean addTrust(UUID owner, UUID target) {
        List<String> list = new ArrayList<>(data.getStringList("trust." + owner));
        if (list.contains(target.toString())) return false;
        list.add(target.toString());
        data.set("trust." + owner, list);
        save();
        return true;
    }

    public synchronized boolean removeTrust(UUID owner, UUID target) {
        List<String> list = new ArrayList<>(data.getStringList("trust." + owner));
        boolean removed = list.remove(target.toString());
        if (removed) {
            data.set("trust." + owner, list);
            save();
        }
        return removed;
    }

    public synchronized List<UUID> trustList(UUID owner) {
        List<UUID> result = new ArrayList<>();
        for (String raw : data.getStringList("trust." + owner)) {
            try { result.add(UUID.fromString(raw)); } catch (IllegalArgumentException ignored) { }
        }
        return result;
    }

    public synchronized long cooldownEnd(UUID player, String key) {
        return data.getLong("cooldowns." + player + "." + key, 0L);
    }

    public synchronized void setCooldownEnd(UUID player, String key, long endMillis) {
        data.set("cooldowns." + player + "." + key, endMillis);
        save();
    }

    public synchronized int counter(UUID player, String key, int fallback) {
        return data.getInt("counters." + player + "." + key, fallback);
    }

    public synchronized void setCounter(UUID player, String key, int value) {
        data.set("counters." + player + "." + key, value);
        save();
    }

    public synchronized void addRefund(UUID player, List<ItemStack> items) {
        List<ItemStack> all = new ArrayList<>();
        Object existing = data.get("refunds." + player);
        if (existing instanceof List<?> list) {
            for (Object item : list) if (item instanceof ItemStack stack) all.add(stack.clone());
        }
        for (ItemStack item : items) if (item != null && !item.getType().isAir()) all.add(item.clone());
        data.set("refunds." + player, all);
        save();
    }

    public synchronized List<ItemStack> takeRefunds(UUID player) {
        List<ItemStack> result = new ArrayList<>();
        Object existing = data.get("refunds." + player);
        if (existing instanceof List<?> list) {
            for (Object item : list) if (item instanceof ItemStack stack) result.add(stack.clone());
        }
        data.set("refunds." + player, null);
        save();
        return result;
    }
}
