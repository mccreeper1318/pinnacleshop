package com.pinnaclesmp.pinnacleshop.shop;

import com.pinnaclesmp.pinnacleshop.model.LocationKey;
import com.pinnaclesmp.pinnacleshop.model.ShopData;
import org.bukkit.Material;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public final class ShopManager {
    private final JavaPlugin plugin;
    private final File shopsFile;
    private final Map<LocationKey, ShopData> shopsBySign = new HashMap<>();
    private final Map<LocationKey, ShopData> shopsByContainer = new HashMap<>();

    public ShopManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.shopsFile = new File(plugin.getDataFolder(), "shops.yml");
    }

    public int shopCount() {
        return shopsBySign.size();
    }

    public ShopData getBySign(LocationKey signLocation) {
        return shopsBySign.get(signLocation);
    }

    public ShopData getByContainer(LocationKey containerLocation) {
        ShopData direct = shopsByContainer.get(containerLocation);
        if (direct != null) {
            return direct;
        }

        Block block = containerLocation.block();
        if (block == null) {
            return null;
        }

        return findConnectedDoubleChestShop(block);
    }

    public boolean isProtectedBlock(Block block) {
        LocationKey key = LocationKey.from(block);
        return shopsBySign.containsKey(key) || getByContainer(key) != null;
    }

    public boolean isProtectedContainer(Block block) {
        return getByContainer(LocationKey.from(block)) != null;
    }

    public void addShop(ShopData shop) {
        shopsBySign.put(shop.signLocation(), shop);
        for (LocationKey containerLocation : shop.containerLocations()) {
            shopsByContainer.put(containerLocation, shop);
        }
        save();
    }

    public void removeShop(ShopData shop) {
        shopsBySign.remove(shop.signLocation());
        for (LocationKey containerLocation : shop.containerLocations()) {
            shopsByContainer.remove(containerLocation);
        }
        save();
    }

    public void refreshContainerLocations(ShopData shop) {
        Set<LocationKey> discoveredLocations = new HashSet<>();
        for (LocationKey containerLocation : shop.containerLocations()) {
            Block block = containerLocation.block();
            if (block != null && isSupportedShopContainer(block)) {
                discoveredLocations.addAll(containerLocations(block));
            }
        }

        boolean changed = false;
        for (LocationKey discoveredLocation : discoveredLocations) {
            if (shop.addContainerLocation(discoveredLocation)) {
                changed = true;
            }
            shopsByContainer.put(discoveredLocation, shop);
        }

        if (changed) {
            save();
        }
    }

    public Set<LocationKey> containerLocations(Block block) {
        Set<LocationKey> locations = new HashSet<>();
        BlockState state = block.getState();

        if (state instanceof Chest chest) {
            locations.add(LocationKey.from(chest.getBlock()));
            InventoryHolder holder = chest.getInventory().getHolder();
            if (holder instanceof DoubleChest doubleChest) {
                addDoubleChestSide(locations, doubleChest.getLeftSide());
                addDoubleChestSide(locations, doubleChest.getRightSide());
            }
            return locations;
        }

        if (state instanceof Barrel barrel) {
            locations.add(LocationKey.from(barrel.getBlock()));
            return locations;
        }

        return locations;
    }

    public boolean isSupportedShopContainer(Block block) {
        BlockState state = block.getState();
        return state instanceof Chest || state instanceof Barrel;
    }

    public Inventory getContainerInventory(ShopData shop) {
        for (LocationKey location : shop.containerLocations()) {
            Block block = location.block();
            if (block == null) {
                continue;
            }

            BlockState state = block.getState();
            if (state instanceof Chest chest) {
                return chest.getInventory();
            }
            if (state instanceof Barrel barrel) {
                return barrel.getInventory();
            }
        }
        return null;
    }

    public boolean inventoryBelongsToProtectedShop(Inventory inventory) {
        InventoryHolder holder = inventory.getHolder();
        if (holder instanceof Chest chest) {
            return isProtectedContainer(chest.getBlock());
        }
        if (holder instanceof Barrel barrel) {
            return isProtectedContainer(barrel.getBlock());
        }
        if (holder instanceof DoubleChest doubleChest) {
            return sideProtected(doubleChest.getLeftSide()) || sideProtected(doubleChest.getRightSide());
        }
        return false;
    }

    public boolean inventoryBelongsToShop(Inventory inventory, ShopData shop) {
        InventoryHolder holder = inventory.getHolder();
        if (holder instanceof Chest chest) {
            return shop.containerLocations().contains(LocationKey.from(chest.getBlock()));
        }
        if (holder instanceof Barrel barrel) {
            return shop.containerLocations().contains(LocationKey.from(barrel.getBlock()));
        }
        if (holder instanceof DoubleChest doubleChest) {
            return sideBelongsToShop(doubleChest.getLeftSide(), shop) || sideBelongsToShop(doubleChest.getRightSide(), shop);
        }
        return false;
    }

    public void load() {
        shopsBySign.clear();
        shopsByContainer.clear();

        if (!shopsFile.exists()) {
            return;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(shopsFile);
        ConfigurationSection root = config.getConfigurationSection("shops");
        if (root == null) {
            return;
        }

        for (String encodedSignLocation : root.getKeys(false)) {
            Optional<LocationKey> signLocation = LocationKey.decode(encodedSignLocation);
            if (signLocation.isEmpty()) {
                plugin.getLogger().warning("Skipping shop with invalid sign key: " + encodedSignLocation);
                continue;
            }

            String path = "shops." + encodedSignLocation;
            try {
                UUID ownerId = UUID.fromString(config.getString(path + ".owner", ""));
                String ownerName = config.getString(path + ".owner-name", "Unknown");
                String sellMaterialName = config.getString(path + ".sell-material", "");
                String priceMaterialName = config.getString(path + ".price-material", "");
                Material sellMaterial = sellMaterialName == null || sellMaterialName.isBlank() ? null : Material.matchMaterial(sellMaterialName);
                Material priceMaterial = priceMaterialName == null || priceMaterialName.isBlank() ? null : Material.matchMaterial(priceMaterialName);
                int sellAmount = config.getInt(path + ".sell-amount", 0);
                int priceAmount = config.getInt(path + ".price-amount", 0);
                long earnings = config.getLong(path + ".earnings", 0L);
                boolean configured = config.getBoolean(path + ".configured", sellMaterial != null || priceMaterial != null || sellAmount > 0 || priceAmount > 0);

                if (configured && (sellMaterial == null || priceMaterial == null || sellAmount <= 0 || priceAmount <= 0)) {
                    plugin.getLogger().warning("Skipping invalid configured shop at " + signLocation.get().raw());
                    continue;
                }

                if (!configured) {
                    sellMaterial = null;
                    priceMaterial = null;
                    sellAmount = 0;
                    priceAmount = 0;
                    earnings = 0L;
                }

                Set<LocationKey> containerLocations = new HashSet<>();
                for (String encodedContainer : config.getStringList(path + ".containers")) {
                    LocationKey.decode(encodedContainer).ifPresent(containerLocations::add);
                }

                if (containerLocations.isEmpty()) {
                    plugin.getLogger().warning("Skipping shop with no container at " + signLocation.get().raw());
                    continue;
                }

                ShopData shop = new ShopData(
                        signLocation.get(),
                        containerLocations,
                        ownerId,
                        ownerName,
                        sellMaterial,
                        sellAmount,
                        priceMaterial,
                        priceAmount,
                        earnings
                );
                shopsBySign.put(shop.signLocation(), shop);
                for (LocationKey containerLocation : shop.containerLocations()) {
                    shopsByContainer.put(containerLocation, shop);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Skipping invalid shop at " + signLocation.get().raw(), ex);
            }
        }
    }

    public void save() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create plugin data folder.");
            return;
        }

        YamlConfiguration config = new YamlConfiguration();
        for (ShopData shop : shopsBySign.values()) {
            String path = "shops." + shop.signLocation().encoded();
            config.set(path + ".owner", shop.ownerId().toString());
            config.set(path + ".owner-name", shop.ownerName());
            config.set(path + ".configured", shop.isConfigured());
            config.set(path + ".sell-material", shop.sellMaterial() == null ? null : shop.sellMaterial().name());
            config.set(path + ".sell-amount", shop.sellAmount());
            config.set(path + ".price-material", shop.priceMaterial() == null ? null : shop.priceMaterial().name());
            config.set(path + ".price-amount", shop.priceAmount());
            config.set(path + ".earnings", shop.isConfigured() ? shop.earnings() : 0L);
            config.set(path + ".containers", shop.containerLocations().stream().map(LocationKey::encoded).toList());
        }

        try {
            config.save(shopsFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not save shops.yml", ex);
        }
    }

    private ShopData findConnectedDoubleChestShop(Block block) {
        BlockState state = block.getState();
        if (!(state instanceof Chest chest)) {
            return null;
        }

        InventoryHolder holder = chest.getInventory().getHolder();
        if (!(holder instanceof DoubleChest doubleChest)) {
            return null;
        }

        ShopData shop = shopFromDoubleChestSide(doubleChest.getLeftSide());
        if (shop == null) {
            shop = shopFromDoubleChestSide(doubleChest.getRightSide());
        }

        if (shop == null) {
            return null;
        }

        Set<LocationKey> actualLocations = containerLocations(block);
        boolean changed = false;
        for (LocationKey actualLocation : actualLocations) {
            if (shop.addContainerLocation(actualLocation)) {
                changed = true;
            }
            shopsByContainer.put(actualLocation, shop);
        }

        if (changed) {
            save();
        }

        return shop;
    }

    private ShopData shopFromDoubleChestSide(InventoryHolder side) {
        if (side instanceof Chest sideChest) {
            return shopsByContainer.get(LocationKey.from(sideChest.getBlock()));
        }
        return null;
    }

    private void addDoubleChestSide(Set<LocationKey> locations, InventoryHolder side) {
        if (side instanceof Chest sideChest) {
            locations.add(LocationKey.from(sideChest.getBlock()));
        }
    }

    private boolean sideProtected(InventoryHolder side) {
        return side instanceof Chest sideChest && getByContainer(LocationKey.from(sideChest.getBlock())) != null;
    }

    private boolean sideBelongsToShop(InventoryHolder side, ShopData shop) {
        return side instanceof Chest sideChest && getByContainer(LocationKey.from(sideChest.getBlock())) == shop;
    }
}
