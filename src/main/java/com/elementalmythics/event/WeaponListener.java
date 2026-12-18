package com.elementalmythics.event;

import com.elementalmythics.ElementalMythicsPlugin;
import com.elementalmythics.ability.AbilityManager;
import com.elementalmythics.ability.SnowGolemManager;
import com.elementalmythics.data.DataStore;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.recipe.RecipeEditorHolder;
import com.elementalmythics.recipe.RecipeManager;
import com.elementalmythics.recipe.RecipeMenus;
import com.elementalmythics.recipe.RecipeViewHolder;
import com.elementalmythics.ritual.RitualManager;
import com.elementalmythics.weapon.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowman;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.Set;

public final class WeaponListener implements Listener {
    private final ElementalMythicsPlugin plugin;
    private final WeaponManager weapons;
    private final AbilityManager abilities;
    private final SnowGolemManager golems;
    private final RecipeManager recipes;
    private final RecipeMenus menus;
    private final RitualManager rituals;
    private final DataStore data;

    public WeaponListener(ElementalMythicsPlugin plugin, WeaponManager weapons, AbilityManager abilities,
                          SnowGolemManager golems, RecipeManager recipes, RecipeMenus menus,
                          RitualManager rituals, DataStore data) {
        this.plugin = plugin;
        this.weapons = weapons;
        this.abilities = abilities;
        this.golems = golems;
        this.recipes = recipes;
        this.menus = menus;
        this.rituals = rituals;
        this.data = data;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!weapons.isInMainHand(player, WeaponType.FROST_MOURNE)) return;
        event.setCancelled(true);
        if (player.isSneaking()) abilities.activateFrozenGuardians(player);
        else abilities.activateFrostAura(player);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        WeaponType type = weapons.typeOf(player.getInventory().getItemInMainHand());
        if (type == WeaponType.INFERNAL_AXE) {
            event.setCancelled(true);
            if (player.isSneaking()) abilities.activateAxeDash(player);
            else abilities.activateInfernalCircle(player);
        } else if (type == WeaponType.FROST_MACE) {
            event.setCancelled(true);
            if (player.isSneaking()) abilities.armMaceSlam(player);
            else abilities.activateMaceDash(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerCombat(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player target)) return;
        if (event.getDamager() instanceof Player attacker) {
            WeaponType type = weapons.typeOf(attacker.getInventory().getItemInMainHand());
            if (type == WeaponType.FROST_MOURNE) abilities.onSwordHit(attacker, target);
            else if (type == WeaponType.INFERNAL_AXE) abilities.onAxeHit(attacker, target);
            else if (type == WeaponType.FROST_MACE) {
                abilities.onMaceHit(attacker, target);
                if (attacker.getFallDistance() > 1.0f && attacker.getVelocity().getY() < -0.05) {
                    abilities.handleMaceSmash(attacker, target);
                }
            }
        } else if (event.getDamager() instanceof Snowball snowball && golems.isGuardianSnowball(snowball)) {
            java.util.UUID owner = golems.snowballOwner(snowball);
            if (golems.shouldProtectFromGuardian(owner, target)) event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMythicDespawn(ItemDespawnEvent event) {
        if (weapons.isMythic(event.getEntity().getItemStack())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuardianDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Snowman snowman && golems.isGuardian(snowman)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuardianKnockback(io.papermc.paper.event.entity.EntityKnockbackEvent event) {
        if (event.getEntity() instanceof Snowman snowman && golems.isGuardian(snowman)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuardianTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getEntity() instanceof Snowman snowman) || !golems.isGuardian(snowman)) return;
        if (!(event.getTarget() instanceof Player target)) return;
        java.util.UUID owner = golems.guardianOwner(snowman);
        if (golems.shouldProtectFromGuardian(owner, target)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof Snowball snowball) golems.tagSnowballIfGuardian(snowball);
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getEntity() instanceof Snowball snowball && golems.isGuardianSnowball(snowball)) {
            golems.onGuardianSnowballHit(snowball, event.getHitEntity());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerJump(com.destroystokyo.paper.event.player.PlayerJumpEvent event) {
        if (abilities.isFrozen(event.getPlayer()) || abilities.isFrostbitten(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getWorld() == null) return;
        rituals.handleMovement(event.getPlayer(), event.getTo());
        if (!abilities.shouldBlockMovement(event.getPlayer(), event.getFrom(), event.getTo())) return;
        var from = event.getFrom();
        var to = event.getTo();
        if (to.getX() != from.getX() || to.getY() > from.getY() + 0.015 || to.getZ() != from.getZ()) {
            event.setTo(new org.bukkit.Location(from.getWorld(), from.getX(), from.getY(), from.getZ(), to.getYaw(), to.getPitch()));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() != null) rituals.handleMovement(event.getPlayer(), event.getTo());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        Recipe recipe = event.getRecipe();
        WeaponType type = recipes.getType(recipe);
        if (type == null) return;
        if (data.isClaimed(type) || rituals.isReserved(type)) {
            event.getInventory().setResult(new ItemStack(Material.AIR));
            return;
        }
        event.getInventory().setResult(weapons.create(type, null));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        WeaponType type = recipes.getType(event.getRecipe());
        if (type == null) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.isShiftClick()) {
            player.sendMessage("§cMythic weapons must be started with a normal click, not shift-clicked.");
            return;
        }
        if (data.isClaimed(type) || rituals.isReserved(type)) {
            player.sendMessage("§cOnly one " + type.displayName() + " can exist on this server.");
            return;
        }
        CraftingInventory inventory = event.getInventory();
        ItemStack[] matrix = inventory.getMatrix();
        ItemStack[] refund = new ItemStack[matrix.length];
        ItemStack[] remaining = new ItemStack[matrix.length];
        for (int i = 0; i < matrix.length; i++) {
            ItemStack ingredient = matrix[i];
            if (ingredient == null || ingredient.getType().isAir()) continue;
            refund[i] = ingredient.clone();
            refund[i].setAmount(1);
            if (ingredient.getAmount() > 1) {
                remaining[i] = ingredient.clone();
                remaining[i].setAmount(ingredient.getAmount() - 1);
            }
        }
        if (!rituals.start(player, type, refund)) return;
        inventory.setMatrix(remaining);
        inventory.setResult(new ItemStack(Material.AIR));
        player.updateInventory();
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof RecipeViewHolder) {
            event.setCancelled(true);
            return;
        }
        if (!(event.getView().getTopInventory().getHolder() instanceof RecipeEditorHolder holder)) return;
        int slot = event.getRawSlot();
        if (slot == 40) {
            event.setCancelled(true);
            try {
                recipes.saveEditorLayout(holder.type(), event.getView().getTopInventory());
                if (event.getWhoClicked() instanceof Player player) {
                    player.sendMessage("§aRecipe saved for " + holder.type().displayName() + ".");
                }
                event.getWhoClicked().closeInventory();
            } catch (IllegalArgumentException exception) {
                if (event.getWhoClicked() instanceof Player player) player.sendMessage("§c" + exception.getMessage());
            }
            return;
        }
        if (slot == 44) {
            event.setCancelled(true);
            event.getWhoClicked().closeInventory();
            return;
        }
        boolean editable = slot == 10 || slot == 11 || slot == 12 || slot == 19 || slot == 20 || slot == 21 || slot == 28 || slot == 29 || slot == 30;
        if (slot >= 0 && slot < event.getView().getTopInventory().getSize() && !editable) event.setCancelled(true);
        if (event.isShiftClick()) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof RecipeEditorHolder
                || event.getView().getTopInventory().getHolder() instanceof RecipeViewHolder) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (event.getBucket() != Material.WATER_BUCKET) return;
        Block target = event.getBlockClicked().getRelative(event.getBlockFace());
        if (!abilities.isInsideInfernalZone(target.getLocation())) return;
        if (abilities.turnPlacedWaterIntoLava(target, event.getPlayer().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onWaterFlow(BlockFromToEvent event) {
        if (abilities.isIglooProtected(event.getToBlock())) {
            event.setCancelled(true);
            return;
        }
        if (event.getBlock().getType() != Material.WATER) return;
        if (!abilities.isInsideInfernalZone(event.getToBlock().getLocation())) return;
        event.setCancelled(true);
        abilities.onWaterFlow(event.getBlock(), event.getToBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onProtectedBlockBreak(BlockBreakEvent event) {
        if (abilities.isIglooProtected(event.getBlock())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§bThe igloo is magically reinforced and cannot be broken.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProtectedBlockPlace(BlockPlaceEvent event) {
        if (abilities.isIglooProtected(event.getBlockPlaced())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(abilities::isIglooProtected);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(abilities::isIglooProtected);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIglooBurn(org.bukkit.event.block.BlockBurnEvent event) {
        if (abilities.isIglooProtected(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIglooEntityChange(org.bukkit.event.entity.EntityChangeBlockEvent event) {
        if (abilities.isIglooProtected(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIglooPistonExtend(org.bukkit.event.block.BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(abilities::isIglooProtected)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onIglooPistonRetract(org.bukkit.event.block.BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(abilities::isIglooProtected)) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        rituals.cancelForPlayer(event.getPlayer());
        abilities.cleanupPlayer(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            weapons.normalizeMaces(event.getPlayer());
            rituals.deliverRefunds(event.getPlayer());
        });
    }
}
