package dev.e404.engineering;

import dev.e404.engineering.core.*;
import dev.e404.engineering.gui.GuiListener;
import dev.e404.engineering.vehicle.*;
import dev.e404.engineering.workbench.WorkbenchListener;
import dev.e404.engineering.workbench.WorkbenchManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class EngineeringPlugin extends JavaPlugin {
    private final Blueprints blueprints = new Blueprints();
    private final Fuels fuels = new Fuels();
    private final Map<String, VehicleType> vehicleTypes = new HashMap<>();
    private final Map<String, Function<VehicleType, VehicleController>> controllers = new HashMap<>();
    private final Map<String, ResultProvider> results = new HashMap<>();
    private ItemFactory items;
    private WorkbenchManager workbenches;
    private VehicleManager vehicles;

    @Override
    public void onEnable() {
        Keys.init(this);
        saveDefaultConfig();
        if (!new File(getDataFolder(), "blueprints.yml").exists()) saveResource("blueprints.yml", false);
        if (!new File(getDataFolder(), "vehicles.yml").exists()) saveResource("vehicles.yml", false);

        // ---- extension points: register new controllers / result kinds here (or from another plugin) ----
        controllers.put("airplane", AirplaneController::new);
        items = new ItemFactory(this);
        results.put("vehicle", (bp, owner) -> {
            VehicleType t = vehicleTypes.get(bp.resultId());
            if (t == null) return null;
            VehicleData d = new VehicleData();
            d.typeId = t.id; d.owner = owner;
            return items.vehicleItem(t, d);
        });

        loadConfigs();
        workbenches = new WorkbenchManager(this);
        vehicles = new VehicleManager(this);
        Bukkit.getPluginManager().registerEvents(new GuiListener(), this);
        Bukkit.getPluginManager().registerEvents(new WorkbenchListener(this), this);
        Bukkit.getPluginManager().registerEvents(new VehicleListener(this), this);
        EngCommand cmd = new EngCommand(this);
        getCommand("eng").setExecutor(cmd);
        getCommand("eng").setTabCompleter(cmd);
        registerRecipe();
        workbenches.start();
        vehicles.start();
        getLogger().info("404 Engineering enabled: " + blueprints.blueprints.size() + " blueprint(s), " + vehicleTypes.size() + " vehicle type(s).");
    }

    @Override
    public void onDisable() {
        if (vehicles != null) vehicles.shutdown();
        if (workbenches != null) workbenches.shutdown();
        Bukkit.removeRecipe(Keys.RECIPE_TABLE);
    }

    public void loadConfigs() {
        reloadConfig();
        fuels.load(getConfig().getConfigurationSection("fuels"));
        blueprints.load(new File(getDataFolder(), "blueprints.yml"));
        vehicleTypes.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "vehicles.yml"));
        ConfigurationSection s = y.getConfigurationSection("vehicles");
        if (s != null) for (String id : s.getKeys(false)) vehicleTypes.put(id, new VehicleType(id, s.getConfigurationSection(id)));
    }

    private void registerRecipe() {
        Bukkit.removeRecipe(Keys.RECIPE_TABLE);
        if (!getConfig().getBoolean("workbench.recipe-enabled", true)) return;
        ShapedRecipe r = new ShapedRecipe(Keys.RECIPE_TABLE, items.workbenchItem());
        r.shape("III", "PCP", "LLL");
        r.setIngredient('I', Material.IRON_INGOT);
        r.setIngredient('P', Material.PAPER);
        r.setIngredient('C', Material.CRAFTING_TABLE);
        r.setIngredient('L', new RecipeChoice.MaterialChoice(Tag.PLANKS));
        Bukkit.addRecipe(r);
    }

    public Blueprints blueprints() { return blueprints; }
    public Fuels fuels() { return fuels; }
    public Map<String, VehicleType> vehicleTypes() { return vehicleTypes; }
    public Map<String, Function<VehicleType, VehicleController>> controllers() { return controllers; }
    public Map<String, ResultProvider> results() { return results; }
    public ItemFactory items() { return items; }
    public WorkbenchManager workbenches() { return workbenches; }
    public VehicleManager vehicles() { return vehicles; }

    public ItemStack createResult(Blueprints.Blueprint bp, java.util.UUID owner) {
        ResultProvider p = results.get(bp.resultKind());
        return p == null ? null : p.create(bp, owner);
    }
}
