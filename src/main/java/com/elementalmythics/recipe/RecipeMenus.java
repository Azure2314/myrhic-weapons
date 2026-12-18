package com.elementalmythics.recipe;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class RecipeMenus {
    private final ElementalMythicsPlugin plugin;
    private final WeaponManager weapons;
    private final RecipeManager recipes;

    public RecipeMenus(ElementalMythicsPlugin plugin, WeaponManager weapons, RecipeManager recipes) {
        this.plugin = plugin;
        this.weapons = weapons;
        this.recipes = recipes;
    }

    public void openRecipes(Player player) {
        RecipeViewHolder holder = new RecipeViewHolder();
        Inventory inventory = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "Mythic Weapon Recipes");
        holder.setInventory(inventory);
        int[] slots = {11, 13, 15};
        int i = 0;
        for (WeaponType type : WeaponType.values()) {
            ItemStack icon = weapons.create(type, null);
            ItemMeta meta = icon.getItemMeta();
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Crafting pattern:");
            Map<Character, Material> materials = recipes.ingredients(type);
            for (String row : recipes.shape(type)) {
                StringBuilder line = new StringBuilder();
                for (char symbol : row.toCharArray()) {
                    line.append(symbol);
                    line.append(' ');
                }
                lore.add(ChatColor.DARK_GRAY + line.toString().trim());
            }
            lore.add(ChatColor.GRAY + "Ingredients:");
            for (Map.Entry<Character, Material> entry : materials.entrySet()) {
                lore.add(ChatColor.WHITE + entry.getKey() + " = " + ChatColor.AQUA + entry.getValue().name());
            }
            lore.add(ChatColor.YELLOW + "Ritual time: 20 minutes");
            lore.add(ChatColor.GRAY + "One of each weapon can exist per server.");
            meta.setLore(lore);
            icon.setItemMeta(meta);
            inventory.setItem(slots[i++], icon);
        }
        player.openInventory(inventory);
    }

    public void openEditor(Player player, WeaponType type) {
        RecipeEditorHolder holder = new RecipeEditorHolder(type);
        Inventory inventory = Bukkit.createInventory(holder, 45, ChatColor.DARK_RED + "Edit Recipe: " + type.displayName());
        holder.setInventory(inventory);
        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, ChatColor.DARK_GRAY + " ");
        for (int slot = 0; slot < inventory.getSize(); slot++) inventory.setItem(slot, filler);
        int[] recipeSlots = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        for (int slot : recipeSlots) inventory.setItem(slot, null);
        inventory.setItem(4, named(Material.PAPER, ChatColor.YELLOW + "Place ingredients in the 3x3 grid"));
        inventory.setItem(40, named(Material.LIME_CONCRETE, ChatColor.GREEN + "Save recipe"));
        inventory.setItem(44, named(Material.BARRIER, ChatColor.RED + "Close without saving"));
        recipes.loadEditorLayout(type, inventory);
        player.openInventory(inventory);
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }
}
