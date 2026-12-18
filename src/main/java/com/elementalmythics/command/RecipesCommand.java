package com.elementalmythics.command;

import com.elementalmythics.recipe.RecipeMenus;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class RecipesCommand implements CommandExecutor {
    private final RecipeMenus menus;
    public RecipesCommand(RecipeMenus menus) { this.menus = menus; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used in-game.");
            return true;
        }
        menus.openRecipes(player);
        return true;
    }
}
