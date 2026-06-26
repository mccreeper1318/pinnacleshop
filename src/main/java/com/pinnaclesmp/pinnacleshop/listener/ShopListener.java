package com.pinnaclesmp.pinnacleshop.listener;

import com.pinnaclesmp.pinnacleshop.PinnacleShopPlugin;
import com.pinnaclesmp.pinnacleshop.menu.ShopMenuHolder;
import com.pinnaclesmp.pinnacleshop.menu.ShopMenuService;
import com.pinnaclesmp.pinnacleshop.menu.ShopMenuType;
import com.pinnaclesmp.pinnacleshop.model.LocationKey;
import com.pinnaclesmp.pinnacleshop.model.ShopData;
import com.pinnaclesmp.pinnacleshop.shop.ShopManager;
import com.pinnaclesmp.pinnacleshop.util.ItemCatalog;
import com.pinnaclesmp.pinnacleshop.util.ItemUtil;
import io.papermc.paper.event.player.PlayerOpenSignEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ShopListener implements Listener {
    private final PinnacleShopPlugin plugin;
    private final ShopManager shopManager;
    private final ShopMenuService menuService;
    private final Map<UUID, LocationKey> stockSessions = new HashMap<>();
    private final Map<UUID, SetupSession> setupSessions = new HashMap<>();
    private final PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();

    public ShopListener(PinnacleShopPlugin plugin, ShopManager shopManager, ShopMenuService menuService) {
        this.plugin = plugin;
        this.shopManager = shopManager;
        this.menuService = menuService;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        String firstLine = plainLine(event, 0);
        if (!isShopTag(firstLine)) {
            return;
        }

        Player player = event.getPlayer();
        Block signBlock = event.getBlock();
        ShopData shop = createUnconfiguredShop(player, signBlock);
        if (shop == null) {
            event.setCancelled(true);
            return;
        }

        event.line(0, Component.text("[shop]"));
        event.line(1, Component.text(shop.ownerName()));
        event.line(2, Component.text("Not configured"));
        event.line(3, Component.text("Right click setup"));
        player.sendMessage(PinnacleShopPlugin.message("Shop created. Right-click the sign to set it up."));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }

        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        LocationKey clickedLocation = LocationKey.from(clicked);

        ShopData signShop = shopManager.getBySign(clickedLocation);
        if (signShop != null) {
            event.setCancelled(true);
            menuService.openMain(player, signShop);
            return;
        }

        if (clicked.getState() instanceof Sign sign && isShopTag(sign.getLine(0))) {
            event.setCancelled(true);
            ShopData created = createUnconfiguredShop(player, clicked);
            if (created != null) {
                setShopSignText(created);
                player.sendMessage(PinnacleShopPlugin.message("Shop created. Right-click the sign again to set it up."));
            }
            return;
        }

        ShopData containerShop = shopManager.getByContainer(clickedLocation);
        if (containerShop != null) {
            event.setCancelled(true);
            player.sendMessage(PinnacleShopPlugin.error("Use the shop sign to interact with this store."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        ShopData signShop = shopManager.getBySign(LocationKey.from(block));
        if (signShop != null) {
            if (!signShop.isOwner(event.getPlayer().getUniqueId())) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(PinnacleShopPlugin.error("Only the shop owner can remove this shop sign."));
                return;
            }

            if (signShop.isConfigured() && signShop.earnings() > 0) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(PinnacleShopPlugin.error("Collect this shop's payments before removing the sign."));
                return;
            }

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (block.getType().isAir()) {
                    shopManager.removeShop(signShop);
                    stockSessions.remove(event.getPlayer().getUniqueId());
                    setupSessions.remove(event.getPlayer().getUniqueId());
                    event.getPlayer().sendMessage(PinnacleShopPlugin.message("Shop removed."));
                }
            });
            return;
        }

        ShopData containerShop = shopManager.getByContainer(LocationKey.from(block));
        if (containerShop != null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(PinnacleShopPlugin.error("Break the shop sign first to unlock this chest or barrel."));
        }
    }


    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        if (!isChestType(placed.getType())) {
            return;
        }

        ShopData adjacentShop = adjacentShopChest(placed);
        if (adjacentShop == null) {
            return;
        }

        if (!adjacentShop.isOwner(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(PinnacleShopPlugin.error("You cannot attach a chest to another player's shop."));
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> shopManager.refreshContainerLocations(adjacentShop));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerOpenSign(PlayerOpenSignEvent event) {
        if (shopManager.getBySign(LocationKey.from(event.getSign().getBlock())) != null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(PinnacleShopPlugin.error("Shop signs cannot be edited. The owner must break the sign to disable the shop."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        Inventory topInventory = event.getView().getTopInventory();
        if (topInventory.getHolder() instanceof ShopMenuHolder holder) {
            event.setCancelled(true);
            handleShopMenuClick(event, player, holder, topInventory);
            return;
        }

        enforceStockInventoryClick(event, player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        Inventory topInventory = event.getView().getTopInventory();
        if (topInventory.getHolder() instanceof ShopMenuHolder) {
            event.setCancelled(true);
            return;
        }

        ShopData shop = currentStockShop(player);
        if (shop == null || !shopManager.inventoryBelongsToShop(topInventory, shop)) {
            return;
        }

        boolean draggingIntoTop = event.getRawSlots().stream().anyMatch(slot -> slot < topInventory.getSize());
        if (!draggingIntoTop) {
            return;
        }

        ItemStack cursor = event.getOldCursor();
        if (!ItemUtil.isEmpty(cursor) && cursor.getType() != shop.sellMaterial()) {
            event.setCancelled(true);
            player.sendMessage(PinnacleShopPlugin.error("This shop can only be stocked with " + menuService.display(shop.sellMaterial()) + "."));
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        LocationKey signLocation = stockSessions.get(event.getPlayer().getUniqueId());
        if (signLocation == null) {
            return;
        }

        ShopData shop = shopManager.getBySign(signLocation);
        if (shop == null || shopManager.inventoryBelongsToShop(event.getInventory(), shop)) {
            stockSessions.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        stockSessions.remove(event.getPlayer().getUniqueId());
        setupSessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryMove(InventoryMoveItemEvent event) {
        if (shopManager.inventoryBelongsToProtectedShop(event.getSource()) || shopManager.inventoryBelongsToProtectedShop(event.getDestination())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryPickup(InventoryPickupItemEvent event) {
        if (shopManager.inventoryBelongsToProtectedShop(event.getInventory())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (shopManager.isProtectedBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(shopManager::isProtectedBlock);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(shopManager::isProtectedBlock);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(shopManager::isProtectedBlock)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(shopManager::isProtectedBlock)) {
            event.setCancelled(true);
        }
    }

    private void handleShopMenuClick(InventoryClickEvent event, Player player, ShopMenuHolder holder, Inventory topInventory) {
        ShopData shop = shopManager.getBySign(holder.signLocation());
        if (shop == null) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop no longer exists."));
            setupSessions.remove(player.getUniqueId());
            return;
        }

        if (event.getClickedInventory() == null || event.getClickedInventory() != topInventory) {
            return;
        }

        switch (holder.type()) {
            case MAIN -> handleMainMenuClick(event, player, shop);
            case SELECT_SELL_ITEM, SELECT_PRICE_ITEM -> handleItemPickerClick(event, player, shop, holder);
            case SELECT_SELL_AMOUNT, SELECT_PRICE_AMOUNT -> handleAmountPickerClick(event, player, shop, holder);
            case CONFIRM_SETUP -> handleConfirmClick(event, player, shop);
        }
    }

    private void handleMainMenuClick(InventoryClickEvent event, Player player, ShopData shop) {
        int slot = event.getSlot();

        if (!shop.isConfigured()) {
            if (!shop.isOwner(player.getUniqueId())) {
                return;
            }
            if (slot == ShopMenuService.SETUP_SLOT) {
                setupSessions.put(player.getUniqueId(), new SetupSession(shop.signLocation()));
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openItemPicker(player, shop.signLocation(), ShopMenuType.SELECT_SELL_ITEM, 0));
            } else if (slot == ShopMenuService.CANCEL_SLOT) {
                plugin.getServer().getScheduler().runTask(plugin, (Runnable) player::closeInventory);
            }
            return;
        }

        if (shop.isOwner(player.getUniqueId())) {
            if (slot == ShopMenuService.OWNER_STOCK_SLOT) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (shopManager.getContainerInventory(shop) == null) {
                        stockSessions.remove(player.getUniqueId());
                        menuService.openStock(player, shop);
                        return;
                    }
                    stockSessions.put(player.getUniqueId(), shop.signLocation());
                    menuService.openStock(player, shop);
                });
            } else if (slot == ShopMenuService.OWNER_COLLECT_SLOT) {
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.collectPayments(player, shop));
            }
        } else {
            if (slot == ShopMenuService.BUY_SLOT) {
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.buy(player, shop));
            } else if (slot == ShopMenuService.CLOSE_SLOT) {
                plugin.getServer().getScheduler().runTask(plugin, (Runnable) player::closeInventory);
            }
        }
    }

    private void handleItemPickerClick(InventoryClickEvent event, Player player, ShopData shop, ShopMenuHolder holder) {
        if (!ensureOwnerSettingUp(player, shop)) {
            return;
        }

        int slot = event.getSlot();
        if (slot == ShopMenuService.PREVIOUS_PAGE_SLOT) {
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openItemPicker(player, shop.signLocation(), holder.type(), holder.page() - 1));
            return;
        }
        if (slot == ShopMenuService.NEXT_PAGE_SLOT) {
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openItemPicker(player, shop.signLocation(), holder.type(), holder.page() + 1));
            return;
        }
        if (slot == ShopMenuService.CANCEL_SETUP_SLOT) {
            setupSessions.remove(player.getUniqueId());
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openMain(player, shop));
            return;
        }
        if (slot < 0 || slot >= ShopMenuService.ITEM_PICKER_PAGE_SIZE) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (ItemUtil.isEmpty(clicked) || !ItemCatalog.isAllowedShopItem(clicked.getType())) {
            return;
        }

        SetupSession session = setupSession(player, shop.signLocation());
        if (holder.type() == ShopMenuType.SELECT_SELL_ITEM) {
            session.sellMaterial = clicked.getType();
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openAmountPicker(player, shop, ShopMenuType.SELECT_SELL_AMOUNT, session.sellMaterial));
        } else {
            session.priceMaterial = clicked.getType();
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openAmountPicker(player, shop, ShopMenuType.SELECT_PRICE_AMOUNT, session.priceMaterial));
        }
    }

    private void handleAmountPickerClick(InventoryClickEvent event, Player player, ShopData shop, ShopMenuHolder holder) {
        if (!ensureOwnerSettingUp(player, shop)) {
            return;
        }

        int slot = event.getSlot();
        SetupSession session = setupSession(player, shop.signLocation());
        Material material = holder.type() == ShopMenuType.SELECT_SELL_AMOUNT ? session.sellMaterial : session.priceMaterial;

        if (slot == ShopMenuService.PREVIOUS_PAGE_SLOT) {
            if (material != null) {
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openAmountPicker(player, shop, holder.type(), material, holder.page() - 1));
            }
            return;
        }
        if (slot == ShopMenuService.NEXT_PAGE_SLOT) {
            if (material != null) {
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openAmountPicker(player, shop, holder.type(), material, holder.page() + 1));
            }
            return;
        }
        if (slot == ShopMenuService.CANCEL_SETUP_SLOT) {
            setupSessions.remove(player.getUniqueId());
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openMain(player, shop));
            return;
        }
        if (slot < 0 || slot >= ShopMenuService.AMOUNT_PICKER_PAGE_SIZE) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (ItemUtil.isEmpty(clicked) || clicked.getType() != Material.LIME_STAINED_GLASS_PANE) {
            return;
        }

        int amount = clicked.getAmount();

        if (holder.type() == ShopMenuType.SELECT_SELL_AMOUNT) {
            if (session.sellMaterial == null || !isValidQuantity(session.sellMaterial, amount)) {
                player.sendMessage(PinnacleShopPlugin.error("Choose the item being sold again."));
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openItemPicker(player, shop.signLocation(), ShopMenuType.SELECT_SELL_ITEM, 0));
                return;
            }
            session.sellAmount = amount;
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openItemPicker(player, shop.signLocation(), ShopMenuType.SELECT_PRICE_ITEM, 0));
        } else {
            if (session.priceMaterial == null || !isValidQuantity(session.priceMaterial, amount)) {
                player.sendMessage(PinnacleShopPlugin.error("Choose the price item again."));
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openItemPicker(player, shop.signLocation(), ShopMenuType.SELECT_PRICE_ITEM, 0));
                return;
            }
            session.priceAmount = amount;
            if (!session.isComplete()) {
                player.sendMessage(PinnacleShopPlugin.error("Shop setup was incomplete. Start again."));
                setupSessions.remove(player.getUniqueId());
                plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openMain(player, shop));
                return;
            }
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openConfirmSetup(player, shop, session.sellMaterial, session.sellAmount, session.priceMaterial, session.priceAmount));
        }
    }

    private void handleConfirmClick(InventoryClickEvent event, Player player, ShopData shop) {
        if (!ensureOwnerSettingUp(player, shop)) {
            return;
        }

        int slot = event.getSlot();
        if (slot == ShopMenuService.CONFIRM_CANCEL_SLOT) {
            setupSessions.remove(player.getUniqueId());
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openMain(player, shop));
            return;
        }
        if (slot != ShopMenuService.CONFIRM_DONE_SLOT) {
            return;
        }

        SetupSession session = setupSessions.get(player.getUniqueId());
        if (session == null || !session.isComplete()) {
            player.sendMessage(PinnacleShopPlugin.error("Shop setup was incomplete. Start again."));
            setupSessions.remove(player.getUniqueId());
            plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openMain(player, shop));
            return;
        }

        Inventory stockInventory = shopManager.getContainerInventory(shop);
        if (stockInventory == null) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop's chest or barrel could not be found."));
            return;
        }

        if (!ItemUtil.containsOnlyEmptyOrMaterial(stockInventory, session.sellMaterial)) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("The shop container must be empty or contain only " + menuService.display(session.sellMaterial) + "."));
            return;
        }

        shop.configure(session.sellMaterial, session.sellAmount, session.priceMaterial, session.priceAmount);
        setupSessions.remove(player.getUniqueId());
        shopManager.save();
        setShopSignText(shop);
        player.sendMessage(PinnacleShopPlugin.message("Shop setup complete."));
        plugin.getServer().getScheduler().runTask(plugin, () -> menuService.openMain(player, shop));
    }

    private boolean ensureOwnerSettingUp(Player player, ShopData shop) {
        if (!shop.isOwner(player.getUniqueId())) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("Only the shop owner can set this shop up."));
            return false;
        }
        if (shop.isConfigured()) {
            player.closeInventory();
            player.sendMessage(PinnacleShopPlugin.error("This shop is already configured. Break the sign to remove it."));
            setupSessions.remove(player.getUniqueId());
            return false;
        }
        return true;
    }


    private ShopData adjacentShopChest(Block placed) {
        for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            Block adjacent = placed.getRelative(face);
            if (adjacent.getType() != placed.getType()) {
                continue;
            }

            ShopData shop = shopManager.getByContainer(LocationKey.from(adjacent));
            if (shop != null) {
                return shop;
            }
        }
        return null;
    }

    private boolean isChestType(Material material) {
        return material == Material.CHEST || material == Material.TRAPPED_CHEST;
    }

    private SetupSession setupSession(Player player, LocationKey signLocation) {
        SetupSession existing = setupSessions.get(player.getUniqueId());
        if (existing != null && existing.signLocation.equals(signLocation)) {
            return existing;
        }
        SetupSession created = new SetupSession(signLocation);
        setupSessions.put(player.getUniqueId(), created);
        return created;
    }

    private boolean isValidQuantity(Material material, int amount) {
        return amount >= 1 && amount <= ItemCatalog.maxStackSize(material);
    }

    private ShopData createUnconfiguredShop(Player player, Block signBlock) {
        LocationKey signLocation = LocationKey.from(signBlock);

        if (shopManager.getBySign(signLocation) != null) {
            player.sendMessage(PinnacleShopPlugin.error("This sign is already a shop."));
            return null;
        }

        Block containerBlock = findAttachedContainer(signBlock);
        if (containerBlock == null || !shopManager.isSupportedShopContainer(containerBlock)) {
            player.sendMessage(PinnacleShopPlugin.error("Place the shop sign on a chest, double chest, trapped chest, or barrel."));
            return null;
        }

        Set<LocationKey> containerLocations = shopManager.containerLocations(containerBlock);
        if (containerLocations.isEmpty()) {
            player.sendMessage(PinnacleShopPlugin.error("Could not find a valid shop container."));
            return null;
        }

        for (LocationKey containerLocation : containerLocations) {
            if (shopManager.getByContainer(containerLocation) != null) {
                player.sendMessage(PinnacleShopPlugin.error("That chest or barrel is already protected by a shop."));
                return null;
            }
        }

        Inventory stockInventory = shopManager.getContainerInventory(new ShopData(
                signLocation,
                containerLocations,
                player.getUniqueId(),
                player.getName(),
                null,
                0,
                null,
                0,
                0L
        ));

        if (stockInventory == null) {
            player.sendMessage(PinnacleShopPlugin.error("Could not access the shop container inventory."));
            return null;
        }

        if (!containerIsEmpty(stockInventory)) {
            player.sendMessage(PinnacleShopPlugin.error("The shop chest or barrel must be empty before creating a shop."));
            return null;
        }

        ShopData shop = new ShopData(
                signLocation,
                containerLocations,
                player.getUniqueId(),
                player.getName(),
                null,
                0,
                null,
                0,
                0L
        );
        shopManager.addShop(shop);
        return shop;
    }

    private void setShopSignText(ShopData shop) {
        Block signBlock = shop.signLocation().block();
        if (signBlock == null) {
            return;
        }

        BlockState state = signBlock.getState();
        if (!(state instanceof Sign sign)) {
            return;
        }

        sign.setLine(0, "[shop]");
        sign.setLine(1, shop.ownerName());
        if (shop.isConfigured()) {
            sign.setLine(2, ItemCatalog.display(shop.sellMaterial()) + " x" + shop.sellAmount());
            sign.setLine(3, ItemCatalog.display(shop.priceMaterial()) + " x" + shop.priceAmount());
        } else {
            sign.setLine(2, "Not configured");
            sign.setLine(3, "Right click setup");
        }
        sign.setWaxed(true);
        sign.update(true, false);
    }

    private boolean containerIsEmpty(Inventory inventory) {
        for (ItemStack item : inventory.getContents()) {
            if (!ItemUtil.isEmpty(item)) {
                return false;
            }
        }
        return true;
    }

    private void enforceStockInventoryClick(InventoryClickEvent event, Player player) {
        ShopData shop = currentStockShop(player);
        if (shop == null || !shopManager.inventoryBelongsToShop(event.getView().getTopInventory(), shop)) {
            return;
        }

        Inventory top = event.getView().getTopInventory();
        int rawSlot = event.getRawSlot();
        boolean clickedTop = rawSlot >= 0 && rawSlot < top.getSize();
        ItemStack cursor = event.getCursor();
        ItemStack current = event.getCurrentItem();

        if (clickedTop) {
            InventoryAction action = event.getAction();
            if (action == InventoryAction.HOTBAR_SWAP) {
                ItemStack movingItem = null;
                if (event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
                    movingItem = player.getInventory().getItem(event.getHotbarButton());
                } else if (event.getClick() == ClickType.SWAP_OFFHAND) {
                    movingItem = player.getInventory().getItemInOffHand();
                }

                if (!ItemUtil.isEmpty(movingItem) && movingItem.getType() != shop.sellMaterial()) {
                    cancelBadStock(event, player, shop);
                }
                return;
            }

            if ((action == InventoryAction.PLACE_ALL
                    || action == InventoryAction.PLACE_ONE
                    || action == InventoryAction.PLACE_SOME
                    || action == InventoryAction.SWAP_WITH_CURSOR)
                    && !ItemUtil.isEmpty(cursor)
                    && cursor.getType() != shop.sellMaterial()) {
                cancelBadStock(event, player, shop);
            }
            return;
        }

        if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                && !ItemUtil.isEmpty(current)
                && current.getType() != shop.sellMaterial()) {
            cancelBadStock(event, player, shop);
        }
    }

    private void cancelBadStock(InventoryClickEvent event, Player player, ShopData shop) {
        event.setCancelled(true);
        player.sendMessage(PinnacleShopPlugin.error("This shop can only be stocked with " + menuService.display(shop.sellMaterial()) + "."));
    }

    private ShopData currentStockShop(Player player) {
        LocationKey signLocation = stockSessions.get(player.getUniqueId());
        if (signLocation == null) {
            return null;
        }
        ShopData shop = shopManager.getBySign(signLocation);
        if (shop == null || !shop.isOwner(player.getUniqueId()) || !shop.isConfigured()) {
            stockSessions.remove(player.getUniqueId());
            return null;
        }
        return shop;
    }

    private String plainLine(SignChangeEvent event, int index) {
        Component line = event.line(index);
        return line == null ? "" : plainText.serialize(line).trim();
    }

    private boolean isShopTag(String line) {
        String cleaned = stripBrackets(line).trim();
        return cleaned.equalsIgnoreCase("shop");
    }

    private String stripBrackets(String raw) {
        String text = raw == null ? "" : raw.trim();
        while (text.startsWith("[") && text.endsWith("]") && text.length() >= 2) {
            text = text.substring(1, text.length() - 1).trim();
        }
        return text;
    }

    private Block findAttachedContainer(Block signBlock) {
        BlockData data = signBlock.getBlockData();
        if (data instanceof WallSign wallSign) {
            Block behindSign = signBlock.getRelative(wallSign.getFacing().getOppositeFace());
            if (shopManager.isSupportedShopContainer(behindSign)) {
                return behindSign;
            }
        }

        Block belowSign = signBlock.getRelative(BlockFace.DOWN);
        if (shopManager.isSupportedShopContainer(belowSign)) {
            return belowSign;
        }

        BlockState state = signBlock.getState();
        if (state instanceof Sign) {
            for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN}) {
                Block nearby = signBlock.getRelative(face);
                if (shopManager.isSupportedShopContainer(nearby)) {
                    return nearby;
                }
            }
        }

        return null;
    }

    private static final class SetupSession {
        private final LocationKey signLocation;
        private Material sellMaterial;
        private int sellAmount;
        private Material priceMaterial;
        private int priceAmount;

        private SetupSession(LocationKey signLocation) {
            this.signLocation = signLocation;
        }

        private boolean isComplete() {
            return sellMaterial != null && sellAmount > 0 && priceMaterial != null && priceAmount > 0;
        }
    }
}
