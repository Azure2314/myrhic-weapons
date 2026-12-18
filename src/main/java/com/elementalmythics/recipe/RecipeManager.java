package com.elementalmythics.recipe;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RecipeManager {
    private final ElementalMythicsPlugin plugin;
    private final WeaponManager weapons;

    public RecipeManager(ElementalMythicsPlugin plugin, WeaponManager weapons) {
        this.plugin = plugin;
        this.weapons = weapons;
    }

    public void registerAll() {
        for (WeaponType type : WeaponType.values()) {
            NamespacedKey key = key(type);
            Bukkit.removeRecipe(key);
            String base = path(type);
            List<String> rows = plugin.getConfig().getStringList(base + ".shape");
            if (rows.isEmpty() || rows.size() > 3) {
                plugin.getLogger().warning("Ignoring invalid recipe shape for " + type.id());
                continue;
            }
            ShapedRecipe recipe = new ShapedRecipe(key, weapons.create(type, null));
            try {
                recipe.shape(rows.toArray(new String[0]));
                var section = plugin.getConfig().getConfigurationSection(base + ".ingredients");
                if (section == null) throw new IllegalArgumentException("No ingredients configured");
                for (String symbol : section.getKeys(false)) {
                    if (symbol.length() != 1) continue;
                    Material material = Material.matchMaterial(section.getString(symbol, ""));
                    if (material == null || material.isAir()) throw new IllegalArgumentException("Invalid material for key " + symbol);
                    recipe.setIngredient(symbol.charAt(0), new RecipeChoice.MaterialChoice(material));
                }
                Bukkit.addRecipe(recipe);
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Could not register " + type.id() + " recipe: " + exception.getMessage());
            }
        }
    }

    public NamespacedKey key(WeaponType type) {
        return new NamespacedKey(plugin, "craft_" + type.id());
    }

    public boolean isMythicRecipe(Recipe recipe) {
        return recipe instanceof ShapedRecipe shaped && getType(shaped) != null;
    }

    public WeaponType getType(Recipe recipe) {
        if (!(recipe instanceof ShapedRecipe shaped)) return null;
        for (WeaponType type : WeaponType.values()) if (key(type).equals(shaped.getKey())) return type;
        return null;
    }

    public String path(WeaponType type) {
        return "recipes." + type.id();
    }

    public List<String> shape(WeaponType type) {
        return new ArrayList<>(plugin.getConfig().getStringList(path(type) + ".shape"));
    }

    public Map<Character, Material> ingredients(WeaponType type) {
        Map<Character, Material> result = new LinkedHashMap<>();
        var section = plugin.getConfig().getConfigurationSection(path(type) + ".ingredients");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                if (key.length() != 1) continue;
                Material material = Material.matchMaterial(section.getString(key, ""));
                if (material != null) result.put(key.charAt(0), material);
            }
        }
        return result;
    }

    public void saveEditorLayout(WeaponType type, Inventory editor) {
        int[] slots = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        char[] keys = "ABCDEFGHI".toCharArray();
        String[] rows = {"   ", "   ", "   "};
        Map<String, String> ingredients = new LinkedHashMap<>();
        for (int i = 0; i < slots.length; i++) {
            ItemStack item = editor.getItem(slots[i]);
            if (item == null || item.getType().isAir()) continue;
            int row = i / 3;
            int col = i % 3;
            char[] chars = rows[row].toCharArray();
            chars[col] = keys[i];
            rows[row] = new String(chars);
            ingredients.put(String.valueOf(keys[i]), item.getType().name());
        }
        if (ingredients.isEmpty()) throw new IllegalArgumentException("Place at least one ingredient in the 3x3 grid.");
        String base = path(type);
        plugin.getConfig().set(base + ".shape", List.of(rows));
        plugin.getConfig().set(base + ".ingredients", ingredients);
        plugin.saveConfig();
        registerAll();
    }

    public void loadEditorLayout(WeaponType type, Inventory editor) {
        List<String> rows = shape(type);
        Map<Character, Material> ingredients = ingredients(type);
        int[] slots = {10, 11, 12, 19, 20, 21, 28, 29, 30};
        for (int index = 0; index < 9; index++) {
            int row = index / 3;
            int col = index % 3;
            if (row >= rows.size() || col >= rows.get(row).length()) continue;
            char symbol = rows.get(row).charAt(col);
            Material material = ingredients.get(symbol);
            if (material != null) editor.setItem(slots[index], new ItemStack(material));
        }
    }
}
