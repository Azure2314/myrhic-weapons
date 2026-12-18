package com.elementalmythics.command;

import com.elementalmythics.recipe.RecipeMenus;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class EditRecipeCommand implements CommandExecutor {
    private final RecipeMenus menus;
    public EditRecipeCommand(RecipeMenus menus) { this.menus = menus; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("elementalmythics.recipe.edit")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used in-game.");
            return true;
        }
        if (args.length != 1) {
            sender.sendMessage("§cUsage: /editrecipe <frostmourne|infernal_axe|frost_mace>");
            return true;
        }
        WeaponType type = WeaponType.fromId(args[0]);
        if (type == null) {
            sender.sendMessage("§cUnknown mythic weapon.");
            return true;
        }
        menus.openEditor(player, type);
        return true;
    }
}
