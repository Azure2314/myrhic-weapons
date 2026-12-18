package com.elementalmythics.item;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WeaponManager {
    private final ElementalMythicsPlugin plugin;
    private final NamespacedKey typeKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey itemIdKey;

    public WeaponManager(ElementalMythicsPlugin plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "mythic_weapon");
        this.ownerKey = new NamespacedKey(plugin, "registered_owner");
        this.itemIdKey = new NamespacedKey(plugin, "mythic_item_id");
    }

    public ItemStack create(WeaponType type, UUID owner) {
        Material material = switch (type) {
            case FROST_MOURNE -> Material.NETHERITE_SWORD;
            case INFERNAL_AXE -> Material.NETHERITE_AXE;
            case FROST_MACE -> Material.MACE;
        };
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        String base = "weapons." + type.id() + ".";
        meta.setDisplayName(color(plugin.getConfig().getString(base + "name", type.displayName())));
        List<String> lore = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList(base + "lore")) lore.add(color(line));
        if (!lore.isEmpty()) meta.setLore(lore);
        meta.setUnbreakable(false);
        meta.setItemModel(new NamespacedKey("elementalmythics", type.id()));
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.id());
        if (owner != null) meta.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, owner.toString());
        meta.getPersistentDataContainer().set(itemIdKey, PersistentDataType.STRING, UUID.randomUUID().toString());

        switch (type) {
            case FROST_MOURNE -> {
                enchant(meta, Enchantment.SHARPNESS, 5);
                enchant(meta, Enchantment.LOOTING, 3);
                enchant(meta, Enchantment.KNOCKBACK, 2);
                enchant(meta, Enchantment.SWEEPING_EDGE, 3);
                enchant(meta, Enchantment.UNBREAKING, 3);
                enchant(meta, Enchantment.MENDING, 1);
            }
            case INFERNAL_AXE -> {
                enchant(meta, Enchantment.SHARPNESS, 5);
                enchant(meta, Enchantment.EFFICIENCY, 5);
                enchant(meta, Enchantment.LOOTING, 3);
                enchant(meta, Enchantment.FORTUNE, 3);
                enchant(meta, Enchantment.FIRE_ASPECT, 2);
                enchant(meta, Enchantment.UNBREAKING, 3);
                enchant(meta, Enchantment.MENDING, 1);
            }
            case FROST_MACE -> {
                enchant(meta, Enchantment.DENSITY, 2);
                enchant(meta, Enchantment.WIND_BURST, 1);
            }
        }
        item.setItemMeta(meta);
        return item;
    }

    private void enchant(ItemMeta meta, Enchantment enchantment, int level) {
        meta.addEnchant(enchantment, level, true);
    }

    public boolean isMythic(ItemStack item) {
        return typeOf(item) != null;
    }

    public WeaponType typeOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        return WeaponType.fromId(id);
    }

    public UUID registeredOwner(ItemStack item) {
        if (!isMythic(item)) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        try { return raw == null ? null : UUID.fromString(raw); } catch (IllegalArgumentException ignored) { return null; }
    }

    public UUID itemId(ItemStack item) {
        if (!isMythic(item)) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(itemIdKey, PersistentDataType.STRING);
        try { return raw == null ? null : UUID.fromString(raw); } catch (IllegalArgumentException ignored) { return null; }
    }

    public boolean isInInventory(org.bukkit.entity.Player player, WeaponType type) {
        for (ItemStack item : player.getInventory().getContents()) if (typeOf(item) == type) return true;
        for (ItemStack item : player.getInventory().getArmorContents()) if (typeOf(item) == type) return true;
        return typeOf(player.getInventory().getItemInOffHand()) == type;
    }

    public boolean isInMainHand(org.bukkit.entity.Player player, WeaponType type) {
        return typeOf(player.getInventory().getItemInMainHand()) == type;
    }

    public ItemStack findItem(UUID itemId) {
        if (itemId == null) return null;
        for (org.bukkit.entity.Player player : plugin.getServer().getOnlinePlayers()) {
            for (ItemStack item : player.getInventory().getContents()) if (itemId.equals(itemId(item))) return item;
            if (itemId.equals(itemId(player.getInventory().getItemInOffHand()))) return player.getInventory().getItemInOffHand();
        }
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            for (org.bukkit.entity.Entity entity : world.getEntities()) {
                if (entity instanceof org.bukkit.entity.Item dropped && itemId.equals(itemId(dropped.getItemStack()))) return dropped.getItemStack();
            }
        }
        return null;
    }

    public void setMaceBreachMode(ItemStack item, boolean enabled) {
        if (typeOf(item) != WeaponType.FROST_MACE) return;
        ItemMeta meta = item.getItemMeta();
        if (enabled) {
            meta.removeEnchant(Enchantment.DENSITY);
            meta.addEnchant(Enchantment.BREACH, 2, true);
        } else {
            meta.removeEnchant(Enchantment.BREACH);
            meta.addEnchant(Enchantment.DENSITY, 2, true);
        }
        item.setItemMeta(meta);
    }

    public void setMaceBreachMode(UUID itemId, boolean enabled) {
        if (itemId == null) return;
        for (org.bukkit.entity.Player player : plugin.getServer().getOnlinePlayers()) {
            org.bukkit.inventory.PlayerInventory inventory = player.getInventory();
            ItemStack[] contents = inventory.getContents();
            for (int slot = 0; slot < contents.length; slot++) {
                ItemStack item = contents[slot];
                if (itemId.equals(itemId(item))) {
                    setMaceBreachMode(item, enabled);
                    inventory.setItem(slot, item);
                    return;
                }
            }
            ItemStack offhand = inventory.getItemInOffHand();
            if (itemId.equals(itemId(offhand))) {
                setMaceBreachMode(offhand, enabled);
                inventory.setItemInOffHand(offhand);
                return;
            }
        }
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            for (org.bukkit.entity.Entity entity : world.getEntities()) {
                if (entity instanceof org.bukkit.entity.Item dropped) {
                    ItemStack item = dropped.getItemStack();
                    if (itemId.equals(itemId(item))) {
                        setMaceBreachMode(item, enabled);
                        dropped.setItemStack(item);
                        return;
                    }
                }
            }
        }
    }

    public void normalizeMaces(org.bukkit.entity.Player player) {
        org.bukkit.inventory.PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (typeOf(item) == WeaponType.FROST_MACE && item.getItemMeta().hasEnchant(Enchantment.BREACH)) {
                setMaceBreachMode(item, false);
                inventory.setItem(slot, item);
            }
        }
        ItemStack offhand = inventory.getItemInOffHand();
        if (typeOf(offhand) == WeaponType.FROST_MACE && offhand.getItemMeta().hasEnchant(Enchantment.BREACH)) {
            setMaceBreachMode(offhand, false);
            inventory.setItemInOffHand(offhand);
        }
    }

    public NamespacedKey guardianOwnerKey() {
        return new NamespacedKey(plugin, "guardian_owner");
    }

    public NamespacedKey guardianKey() {
        return new NamespacedKey(plugin, "frost_guardian");
    }

    private String color(String input) {
        return ChatColor.translateAlternateColorCodes('&', input == null ? "" : input);
    }
}
