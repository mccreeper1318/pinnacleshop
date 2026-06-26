package com.pinnaclesmp.pinnacleshop.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ItemCatalog {
    private static final Set<String> BLOCKED_MATERIAL_NAMES = new HashSet<>(Set.of(
            "AIR",
            "CAVE_AIR",
            "VOID_AIR",
            "BARRIER",
            "BEDROCK",
            "COMMAND_BLOCK",
            "CHAIN_COMMAND_BLOCK",
            "REPEATING_COMMAND_BLOCK",
            "COMMAND_BLOCK_MINECART",
            "DEBUG_STICK",
            "LIGHT",
            "STRUCTURE_BLOCK",
            "STRUCTURE_VOID",
            "JIGSAW",
            "SPAWNER",
            "TRIAL_SPAWNER",
            "VAULT",
            "END_PORTAL_FRAME",
            "PLAYER_HEAD",
            "PLAYER_WALL_HEAD",
            "KNOWLEDGE_BOOK",
            "FARMLAND",
            "INFESTED_STONE",
            "INFESTED_COBBLESTONE",
            "INFESTED_STONE_BRICKS",
            "INFESTED_MOSSY_STONE_BRICKS",
            "INFESTED_CRACKED_STONE_BRICKS",
            "INFESTED_CHISELED_STONE_BRICKS",
            "INFESTED_DEEPSLATE",
            "PETRIFIED_OAK_SLAB",
            "REINFORCED_DEEPSLATE"
    ));

    private static final List<Material> SHOP_ITEMS = buildShopItems();

    private ItemCatalog() {
    }

    public static List<Material> shopItems() {
        return SHOP_ITEMS;
    }

    public static boolean isAllowedShopItem(Material material) {
        if (material == null || !material.isItem() || material.isAir()) {
            return false;
        }
        String name = material.name();
        if (BLOCKED_MATERIAL_NAMES.contains(name)) {
            return false;
        }
        return !name.startsWith("LEGACY_");
    }

    public static int[] validQuantities(Material material) {
        int maxStack = new ItemStack(material, 1).getMaxStackSize();
        int safeMax = Math.max(1, maxStack);
        int[] quantities = new int[safeMax];
        for (int amount = 1; amount <= safeMax; amount++) {
            quantities[amount - 1] = amount;
        }
        return quantities;
    }

    public static int maxStackSize(Material material) {
        return Math.max(1, new ItemStack(material, 1).getMaxStackSize());
    }

    public static String display(Material material) {
        return material.name().toLowerCase(Locale.ROOT);
    }

    private static List<Material> buildShopItems() {
        List<Material> materials = new ArrayList<>();
        for (Material material : Material.values()) {
            if (isAllowedShopItem(material)) {
                materials.add(material);
            }
        }
        materials.sort(Comparator.comparing(ItemCatalog::display));
        return List.copyOf(materials);
    }
}
