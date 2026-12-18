package com.elementalmythics.recipe;

import com.elementalmythics.weapon.WeaponType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class RecipeEditorHolder implements InventoryHolder {
    private final WeaponType type;
    private Inventory inventory;

    public RecipeEditorHolder(WeaponType type) { this.type = type; }
    public WeaponType type() { return type; }
    public void setInventory(Inventory inventory) { this.inventory = inventory; }
    @Override public Inventory getInventory() { return inventory; }
}
