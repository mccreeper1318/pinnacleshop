package com.pinnaclesmp.pinnacleshop.menu;

import com.pinnaclesmp.pinnacleshop.model.LocationKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ShopMenuHolder implements InventoryHolder {
    private final LocationKey signLocation;
    private final ShopMenuType type;
    private final int page;
    private Inventory inventory;

    public ShopMenuHolder(LocationKey signLocation, ShopMenuType type) {
        this(signLocation, type, 0);
    }

    public ShopMenuHolder(LocationKey signLocation, ShopMenuType type, int page) {
        this.signLocation = signLocation;
        this.type = type;
        this.page = page;
    }

    public LocationKey signLocation() {
        return signLocation;
    }

    public ShopMenuType type() {
        return type;
    }

    public int page() {
        return page;
    }

    public void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
