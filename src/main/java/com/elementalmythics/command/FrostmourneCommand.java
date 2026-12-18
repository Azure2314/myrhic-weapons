package com.elementalmythics.command;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.data.DataStore;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.recipe.RecipeManager;
import com.elementalmythics.recipe.RecipeMenus;
import com.elementalmythics.ritual.RitualManager;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public final class FrostmourneCommand implements CommandExecutor {
    private final ElementalMythicsPlugin plugin;
    private final DataStore data;
    private final WeaponManager weapons;
    private final RecipeManager recipes;
    private final RecipeMenus menus;
    private final RitualManager rituals;

    public FrostmourneCommand(ElementalMythicsPlugin plugin, DataStore data, WeaponManager weapons,
                              RecipeManager recipes, RecipeMenus menus, RitualManager rituals) {
        this.plugin = plugin;
        this.data = data;
        this.weapons = weapons;
        this.recipes = recipes;
        this.menus = menus;
        this.rituals = rituals;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("recipe")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Use /recipes from in-game to view the recipe menu.");
                return true;
            }
            menus.openRecipes(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("elementalmythics.command.reload")) {
                sender.sendMessage("§cYou do not have permission.");
                return true;
            }
            plugin.reloadConfig();
            recipes.registerAll();
            sender.sendMessage("§aElementalMythics configuration and recipes reloaded.");
            return true;
        }
        if (args[0].equalsIgnoreCase("give")) {
            if (!sender.hasPermission("elementalmythics.command.give")) {
                sender.sendMessage("§cYou do not have permission.");
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage("§cUsage: /frostmourne give <player>");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage("§cThat player must be online.");
                return true;
            }
            WeaponType type = WeaponType.FROST_MOURNE;
            if (data.isClaimed(type) || rituals.isReserved(type)) {
                sender.sendMessage("§cFrostmourne has already been claimed or is being forged.");
                return true;
            }
            data.claim(type, target.getUniqueId());
            ItemStack item = weapons.create(type, target.getUniqueId());
            Map<Integer, ItemStack> leftovers = target.getInventory().addItem(item);
            leftovers.values().forEach(stack -> target.getWorld().dropItemNaturally(target.getLocation(), stack));
            target.sendMessage("§bAn administrator has granted you Frostmourne.");
            sender.sendMessage("§aFrostmourne given to " + target.getName() + ".");
            return true;
        }
        sender.sendMessage("§e/frostmourne give <player> §7- Admin: grant the unique Frostmourne\n"
                + "§e/frostmourne reload §7- Reload configuration and recipes\n"
                + "§e/frostmourne recipe §7- View mythic recipes");
        return true;
    }
}
