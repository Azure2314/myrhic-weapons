package com.elementalmythics;

import com.elementalmythics.ability.AbilityManager;
import com.elementalmythics.ability.CooldownManager;
import com.elementalmythics.ability.SnowGolemManager;
import com.elementalmythics.ability.TrustManager;
import com.elementalmythics.command.EditRecipeCommand;
import com.elementalmythics.command.FrostmourneCommand;
import com.elementalmythics.command.RecipesCommand;
import com.elementalmythics.command.TrustCommand;
import com.elementalmythics.command.WieldersCommand;
import com.elementalmythics.config.ConfigurationManager;
import com.elementalmythics.data.DataStore;
import com.elementalmythics.event.WeaponListener;
import com.elementalmythics.item.WeaponManager;
import com.elementalmythics.recipe.RecipeManager;
import com.elementalmythics.recipe.RecipeMenus;
import com.elementalmythics.ritual.RitualManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class ElementalMythicsPlugin extends JavaPlugin {
    private ConfigurationManager configurationManager;
    private DataStore dataStore;
    private WeaponManager weaponManager;
    private CooldownManager cooldownManager;
    private TrustManager trustManager;
    private RecipeManager recipeManager;
    private RecipeMenus recipeMenus;
    private RitualManager ritualManager;
    private SnowGolemManager snowGolemManager;
    private AbilityManager abilityManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configurationManager = new ConfigurationManager(this);
        dataStore = new DataStore(this);
        weaponManager = new WeaponManager(this);
        cooldownManager = new CooldownManager(dataStore);
        trustManager = new TrustManager(dataStore);
        recipeManager = new RecipeManager(this, weaponManager);
        ritualManager = new RitualManager(this, dataStore, weaponManager);
        snowGolemManager = new SnowGolemManager(this, weaponManager, trustManager);
        abilityManager = new AbilityManager(this, weaponManager, cooldownManager, trustManager, snowGolemManager);
        snowGolemManager.setFrostbiteHandler(abilityManager::applyFrostbite);
        recipeMenus = new RecipeMenus(this, weaponManager, recipeManager);

        recipeManager.registerAll();
        Bukkit.getPluginManager().registerEvents(new WeaponListener(this, weaponManager, abilityManager,
                snowGolemManager, recipeManager, recipeMenus, ritualManager, dataStore), this);

        getCommand("frostmourne").setExecutor(new FrostmourneCommand(this, dataStore, weaponManager, recipeManager, recipeMenus, ritualManager));
        getCommand("recipes").setExecutor(new RecipesCommand(recipeMenus));
        getCommand("editrecipe").setExecutor(new EditRecipeCommand(recipeMenus));
        TrustCommand trustCommand = new TrustCommand(trustManager);
        getCommand("trust").setExecutor(trustCommand);
        getCommand("untrust").setExecutor(trustCommand);
        getCommand("trustlist").setExecutor(trustCommand);
        getCommand("wielders").setExecutor(new WieldersCommand(weaponManager, dataStore));

        getLogger().info("ElementalMythics enabled for Paper 1.21.11.");
    }

    @Override
    public void onDisable() {
        if (ritualManager != null) ritualManager.cancelAllAndRefund();
        if (abilityManager != null) abilityManager.shutdown();
        if (snowGolemManager != null) snowGolemManager.shutdown();
        if (dataStore != null) dataStore.save();
    }

    public ConfigurationManager configuration() { return configurationManager; }
    public DataStore data() { return dataStore; }
    public WeaponManager weapons() { return weaponManager; }
    public CooldownManager cooldowns() { return cooldownManager; }
    public TrustManager trusts() { return trustManager; }
    public RecipeManager recipes() { return recipeManager; }
    public RitualManager rituals() { return ritualManager; }
    public AbilityManager abilities() { return abilityManager; }
}
