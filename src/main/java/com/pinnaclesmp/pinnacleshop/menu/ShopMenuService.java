package com.pinnaclesmp.pinnacleshop.menu;

import com.pinnaclesmp.pinnacleshop.PinnacleShopPlugin;
import com.pinnaclesmp.pinnacleshop.model.LocationKey;
import com.pinnaclesmp.pinnacleshop.model.ShopData;
import com.pinnaclesmp.pinnacleshop.shop.ShopManager;
import com.pinnaclesmp.pinnacleshop.util.ItemCatalog;
import com.pinnaclesmp.pinnacleshop.util.ItemUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ShopMenuService {
    public static final int OWNER_STOCK_SLOT = 11;
    public static final int OWNER_COLLECT_SLOT = 15;
    public static final int BUY_SLOT = 11;
    public static final int CLOSE_SLOT = 15;
    public static final int SETUP_SLOT = 13;
    public static final int CANCEL_SLOT = 26;
    public static final int PREVIOUS_PAGE_SLOT = 45;
    public static final int CANCEL_SETUP_SLOT = 49;
    public static final int NEXT_PAGE_SLOT = 53;
    public static final int CONFIRM_DONE_SLOT = 11;
    public static final int CONFIRM_CANCEL_SLOT = 15;
    public static final int ITEM_PICKER_PAGE_SIZE = 45;
    public static final int AMOUNT_PICKER_PAGE_SIZE = 45;

    private final PinnacleShopPlugin plugin;
    private final ShopManager shopManager;

    public ShopMenuService(PinnacleShopPlugin plugin, ShopManager shopManager) {
        this.plugin = plugin;
        this.shopManager = shopManager;
    }

    public void openMain(Player player, ShopData shop) {
        ShopMenuHolder holder = new ShopMenuHolder(shop.signLocation(), ShopMenuType.MAIN);
        Inventory inventory = Bukkit.createInventory(holder, 27, "PinnacleShop");
        holder.inventory(inventory);

        fill(inventory, Material.GRAY_STAINED_GLASS_PANE);

        if (!shop.isConfigured()) {
            if (shop.isOwner(player.getUniqueId())) {
                inventory.setItem(SETUP_SLOT, namedItem(
                        Material.LIME_STAINED_GLASS_PANE,
                        "Setup Shop",
                        NamedTextColor.GREEN,
                        List.of(Component.text("Choose what this shop will sell.", NamedTextColor.GRAY))
                ));
                inventory.setItem(CANCEL_SLOT, namedItem(
                        Material.RED_STAINED_GLASS_PANE,
                        "Close",
                        NamedTextColor.RED,
                        List.of(Component.text("Break the sign to delete this unfinished shop.", NamedTextColor.GRAY))
                ));
            } else {
                inventory.setItem(13, namedItem(
                        Material.RED_STAINED_GLASS_PANE,
                        "Shop Not Configured",
                        NamedTextColor.RED,
                        List.of(Component.text("The owner has not finished setting this shop up yet.", NamedTextColor.GRAY))
                ));
            }
            player.openInventory(inventory);
            return;
        }

        inventory.setItem(13, namedItem(
                shop.sellMaterial(),
                display(shop.sellMaterial()) + " x" + shop.sellAmount(),
                NamedTextColor.YELLOW,
                List.of(Component.text("Price: " + display(shop.priceMaterial()) + " x" + shop.priceAmount(), NamedTextColor.GRAY))
        ));

        boolean owner = shop.isOwner(player.getUniqueId());
        if (owner) {
            inventory.setItem(OWNER_STOCK_SLOT, namedItem(
                    Material.LIME_STAINED_GLASS_PANE,
                    "Open Stock",
                    NamedTextColor.GREEN,
                    List.of(
                            Component.text("Deposit only: " + display(shop.sellMaterial()), NamedTextColor.GRAY),
                            Component.text("Sale amount: " + shop.sellAmount(), NamedTextColor.GRAY)
                    )
            ));
            inventory.setItem(OWNER_COLLECT_SLOT, namedItem(
                    Material.RED_STAINED_GLASS_PANE,
                    "Collect Payments",
                    NamedTextColor.RED,
                    List.of(
                            Component.text("Stored payments: " + shop.earnings() + " " + display(shop.priceMaterial()), NamedTextColor.GRAY),
                            Component.text("Price per sale: " + shop.priceAmount(), NamedTextColor.GRAY)
                    )
            ));
        } else {
            inventory.setItem(BUY_SLOT, namedItem(
                    Material.LIME_STAINED_GLASS_PANE,
                    "Buy Item",
                    NamedTextColor.GREEN,
                    List.of(
                            Component.text("Receive: " + shop.sellAmount() + " " + display(shop.sellMaterial()), NamedTextColor.GRAY),
                            Component.text("Cost: " + shop.priceAmount() + " " + display(shop.priceMaterial()), NamedTextColor.GRAY)
                    )
            ));
            inventory.setItem(CLOSE_SLOT, namedItem(
                    Material.RED_STAINED_GLASS_PANE,
                    "Close",
                    NamedTextColor.RED,
                    List.of(Component.text("Close this shop menu.", NamedTextColor.GRAY))
            ));
        }

        player.openInventory(inventory);
    }

    public void openItemPicker(Player player, LocationKey signLocation, ShopMenuType type, int page) {
        List<Material> items = ItemCatalog.shopItems();
        int maxPage = Math.max(0, (items.size() - 1) / ITEM_PICKER_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        String title = type == ShopMenuType.SELECT_SELL_ITEM ? "Choose Item to Sell" : "Choose Price Item";
        ShopMenuHolder holder = new ShopMenuHolder(signLocation, type, safePage);
        Inventory inventory = Bukkit.createInventory(holder, 54, title);
        holder.inventory(inventory);

        int start = safePage * ITEM_PICKER_PAGE_SIZE;
        int end = Math.min(start + ITEM_PICKER_PAGE_SIZE, items.size());
        for (int i = start; i < end; i++) {
            Material material = items.get(i);
            inventory.setItem(i - start, namedItem(
                    material,
                    display(material),
                    NamedTextColor.YELLOW,
                    List.of(Component.text("Click to select this item.", NamedTextColor.GRAY))
            ));
        }

        inventory.setItem(PREVIOUS_PAGE_SLOT, namedItem(
                Material.ARROW,
                "Previous Page",
                NamedTextColor.YELLOW,
                List.of(Component.text("Page " + (safePage + 1) + " of " + (maxPage + 1), NamedTextColor.GRAY))
        ));
        inventory.setItem(CANCEL_SETUP_SLOT, namedItem(
                Material.RED_STAINED_GLASS_PANE,
                "Cancel Setup",
                NamedTextColor.RED,
                List.of(Component.text("Return to the shop menu.", NamedTextColor.GRAY))
        ));
        inventory.setItem(NEXT_PAGE_SLOT, namedItem(
                Material.ARROW,
                "Next Page",
                NamedTextColor.YELLOW,
                List.of(Component.text("Page " + (safePage + 1) + " of " + (maxPage + 1), NamedTextColor.GRAY))
        ));

        player.openInventory(inventory);
    }

    public void openAmountPicker(Player player, ShopData shop, ShopMenuType type, Material material) {
        openAmountPicker(player, shop, type, material, 0);
    }

    public void openAmountPicker(Player player, ShopData shop, ShopMenuType type, Material material, int page) {
        int[] quantities = ItemCatalog.validQuantities(material);
        int maxPage = Math.max(0, (quantities.length - 1) / AMOUNT_PICKER_PAGE_SIZE);
        int safePage = Math.max(0, Math.min(page, maxPage));

        String title = type == ShopMenuType.SELECT_SELL_AMOUNT ? "Choose Sell Quantity" : "Choose Price Quantity";
        ShopMenuHolder holder = new ShopMenuHolder(shop.signLocation(), type, safePage);
        Inventory inventory = Bukkit.createInventory(holder, 54, title);
        holder.inventory(inventory);

        int start = safePage * AMOUNT_PICKER_PAGE_SIZE;
        int end = Math.min(start + AMOUNT_PICKER_PAGE_SIZE, quantities.length);
        for (int i = start; i < end; i++) {
            int amount = quantities[i];
            ItemStack item = namedItem(
                    Material.LIME_STAINED_GLASS_PANE,
                    "x" + amount,
                    NamedTextColor.GREEN,
                    List.of(
                            Component.text("Item: " + display(material), NamedTextColor.GRAY),
                            Component.text("Click to use quantity " + amount + ".", NamedTextColor.GRAY)
                    )
            );
            item.setAmount(amount);
            inventory.setItem(i - start, item);
        }

        inventory.setItem(PREVIOUS_PAGE_SLOT, namedItem(
                Material.ARROW,
                "Previous Page",
                NamedTextColor.YELLOW,
                List.of(Component.text("Page " + (safePage + 1) + " of " + (maxPage + 1), NamedTextColor.GRAY))
        ));
        inventory.setItem(CANCEL_SETUP_SLOT, namedItem(
                Material.RED_STAINED_GLASS_PANE,
                "Cancel Setup",
                NamedTextColor.RED,
                List.of(Component.text("Return to the shop menu.", NamedTextColor.GRAY))
        ));
        inventory.setItem(NEXT_PAGE_SLOT, namedItem(
                Material.ARROW,
                "Next Page",
                NamedTextColor.YELLOW,
                List.of(Component.text("Page " + (safePage + 1) + " of " + (maxPage + 1), NamedTextColor.GRAY))
        ));

        player.openInventory(inventory);
    }

    public void openConfirmSetup(Player player, ShopData shop, Material sellMaterial, int sellAmount, Material priceMaterial, int priceAmount) {
        ShopMenuHolder holder = new ShopMenuHolder(shop.signLocation(), ShopMenuType.CONFIRM_SETUP);
        Inventory inventory = Bukkit.createInventory(holder, 27, "Confirm Shop Setup");
        holder.inventory(inventory);
        fill(inventory, Material.GRAY_STAINED_GLASS_PANE);

        inventory.setItem(4, namedItem(
                sellMaterial,
                "Sell: " + display(sellMaterial) + " x" + sellAmount,
                NamedTextColor.YELLOW,
                List.of(Component.text("Buyers will receive this.", NamedTextColor.GRAY))
        ));
        inventory.setItem(22, namedItem(
                priceMaterial,
                "Price: " + display(priceMaterial) + " x" + priceAmount,
                NamedTextColor.YELLOW,
                List.of(Component.text("Buyers will pay this.", NamedTextColor.GRAY))
        ));
        inventory.setItem(CONFIRM_DONE_SLOT, namedItem(
                Material.LIME_STAINED_GLASS_PANE,
                "Done",
                NamedTextColor.GREEN,
                List.of(Component.text("Finalize this shop permanently.", NamedTextColor.GRAY))
        ));
        inventory.setItem(CONFIRM_CANCEL_SLOT, namedItem(
                Material.RED_STAINED_GLASS_PANE,
                "Cancel",
                NamedTextColor.RED,
                List.of(Component.text("Return to the shop menu without saving.", NamedTextColor.GRAY))
        ));

        player.openInventory(inventory);
    }

    public void openStock(Player player, ShopData shop) {
        if (!shop.isConfigured()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("Finish setting up this shop before stocking it."));
            return;
        }

        Inventory stockInventory = shopManager.getContainerInventory(shop);
        if (stockInventory == null) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop's chest could not be found."));
            return;
        }
        player.openInventory(stockInventory);
    }

    public void buy(Player player, ShopData shop) {
        if (!shop.isConfigured()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop has not been configured yet."));
            return;
        }

        Inventory stockInventory = shopManager.getContainerInventory(shop);
        if (stockInventory == null) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop's chest could not be found."));
            return;
        }

        if (ItemUtil.countMaterial(stockInventory, shop.sellMaterial()) < shop.sellAmount()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("There are not enough items in the store to buy."));
            return;
        }

        if (ItemUtil.countMaterial(player.getInventory(), shop.priceMaterial()) < shop.priceAmount()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("You do not have enough " + display(shop.priceMaterial()) + " to buy from this store."));
            return;
        }

        List<ItemStack> incoming = ItemUtil.peekMaterialStacks(stockInventory, shop.sellMaterial(), shop.sellAmount());
        if (incoming.isEmpty()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("There are not enough items in the store to buy."));
            return;
        }

        if (!ItemUtil.canFitAfterPayment(player.getInventory(), shop.priceMaterial(), shop.priceAmount(), incoming)) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("Not enough inventory room to complete purchase."));
            return;
        }

        List<ItemStack> soldItems = ItemUtil.takeMaterialStacks(stockInventory, shop.sellMaterial(), shop.sellAmount());
        if (soldItems.isEmpty()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("There are not enough items in the store to buy."));
            return;
        }

        ItemUtil.removeMaterial(player.getInventory(), shop.priceMaterial(), shop.priceAmount());
        ItemUtil.giveStacks(player.getInventory(), soldItems);
        shop.addEarnings(shop.priceAmount());
        shopManager.save();

        player.sendMessage(PinnacleShopPlugin.message("Purchase complete."));
        openMain(player, shop);
    }

    public void collectPayments(Player player, ShopData shop) {
        if (!shop.isConfigured()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop has not been configured yet."));
            return;
        }

        if (shop.earnings() <= 0) {
            player.sendMessage(PinnacleShopPlugin.error("This shop has no payments to collect."));
            openMain(player, shop);
            return;
        }

        int canFit = ItemUtil.fitAmount(player.getInventory(), shop.priceMaterial(), shop.earnings());
        if (canFit <= 0) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("Not enough inventory room to collect payments."));
            return;
        }

        long toCollect = Math.min(shop.earnings(), canFit);
        ItemUtil.giveMaterial(player.getInventory(), shop.priceMaterial(), toCollect);
        shop.removeEarnings(toCollect);
        shopManager.save();

        if (shop.earnings() > 0) {
            player.sendMessage(PinnacleShopPlugin.message("Collected " + toCollect + " " + display(shop.priceMaterial()) + ". " + shop.earnings() + " remain stored."));
        } else {
            player.sendMessage(PinnacleShopPlugin.message("Collected " + toCollect + " " + display(shop.priceMaterial()) + "."));
        }
        openMain(player, shop);
    }

    public String display(Material material) {
        return material == null ? "not_configured" : material.name().toLowerCase(Locale.ROOT);
    }

    private void fill(Inventory inventory, Material material) {
        ItemStack filler = namedItem(material, " ", NamedTextColor.DARK_GRAY, List.of());
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }

    private ItemStack namedItem(Material material, String name, NamedTextColor color, List<Component> lore) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name, color));
            meta.lore(new ArrayList<>(lore));
            item.setItemMeta(meta);
        }
        return item;
    }
}
