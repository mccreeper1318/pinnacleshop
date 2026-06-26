package com.pinnaclesmp.pinnacleshop;

import com.pinnaclesmp.pinnacleshop.listener.ShopListener;
import com.pinnaclesmp.pinnacleshop.menu.ShopMenuService;
import com.pinnaclesmp.pinnacleshop.shop.ShopManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.java.JavaPlugin;

public final class PinnacleShopPlugin extends JavaPlugin {
    private ShopManager shopManager;
    private ShopMenuService menuService;

    @Override
    public void onEnable() {
        this.shopManager = new ShopManager(this);
        this.shopManager.load();

        this.menuService = new ShopMenuService(this, shopManager);

        getServer().getPluginManager().registerEvents(new ShopListener(this, shopManager, menuService), this);

        getLogger().info("PinnacleShop enabled with " + shopManager.shopCount() + " loaded shop(s).");
    }

    @Override
    public void onDisable() {
        if (shopManager != null) {
            shopManager.save();
        }
    }

    public static Component message(String text) {
        return Component.text("[PinnacleShop] ", NamedTextColor.GOLD)
                .append(Component.text(text, NamedTextColor.YELLOW));
    }

    public static Component error(String text) {
        return Component.text("[PinnacleShop] ", NamedTextColor.RED)
                .append(Component.text(text, NamedTextColor.GRAY));
    }
}
