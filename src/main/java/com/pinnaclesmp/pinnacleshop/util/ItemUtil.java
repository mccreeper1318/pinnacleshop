package com.pinnaclesmp.pinnacleshop.util;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;

public final class ItemUtil {
    private ItemUtil() {
    }

    public static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }

    public static int countMaterial(Inventory inventory, Material material) {
        int total = 0;
        for (ItemStack item : inventory.getContents()) {
            if (!isEmpty(item) && item.getType() == material) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public static int countMaterial(PlayerInventory inventory, Material material) {
        int total = 0;
        for (ItemStack item : inventory.getStorageContents()) {
            if (!isEmpty(item) && item.getType() == material) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public static boolean containsOnlyEmptyOrMaterial(Inventory inventory, Material material) {
        for (ItemStack item : inventory.getContents()) {
            if (!isEmpty(item) && item.getType() != material) {
                return false;
            }
        }
        return true;
    }

    public static List<ItemStack> peekMaterialStacks(Inventory inventory, Material material, int amount) {
        List<ItemStack> result = new ArrayList<>();
        int remaining = amount;

        for (ItemStack item : inventory.getContents()) {
            if (remaining <= 0) {
                break;
            }
            if (isEmpty(item) || item.getType() != material) {
                continue;
            }

            int taking = Math.min(remaining, item.getAmount());
            ItemStack clone = item.clone();
            clone.setAmount(taking);
            result.add(clone);
            remaining -= taking;
        }

        if (remaining > 0) {
            return List.of();
        }
        return result;
    }

    public static List<ItemStack> takeMaterialStacks(Inventory inventory, Material material, int amount) {
        List<ItemStack> result = new ArrayList<>();
        int remaining = amount;

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (remaining <= 0) {
                break;
            }

            ItemStack item = inventory.getItem(slot);
            if (isEmpty(item) || item.getType() != material) {
                continue;
            }

            int taking = Math.min(remaining, item.getAmount());
            ItemStack clone = item.clone();
            clone.setAmount(taking);
            result.add(clone);

            int leftover = item.getAmount() - taking;
            if (leftover <= 0) {
                inventory.setItem(slot, null);
            } else {
                item.setAmount(leftover);
                inventory.setItem(slot, item);
            }

            remaining -= taking;
        }

        if (remaining > 0) {
            // This should not happen if callers validated first.
            for (ItemStack item : result) {
                inventory.addItem(item);
            }
            return List.of();
        }

        return result;
    }

    public static void removeMaterial(PlayerInventory inventory, Material material, int amount) {
        int remaining = amount;
        ItemStack[] contents = inventory.getStorageContents();

        for (int slot = 0; slot < contents.length; slot++) {
            if (remaining <= 0) {
                break;
            }

            ItemStack item = contents[slot];
            if (isEmpty(item) || item.getType() != material) {
                continue;
            }

            int taking = Math.min(remaining, item.getAmount());
            int leftover = item.getAmount() - taking;
            if (leftover <= 0) {
                contents[slot] = null;
            } else {
                item = item.clone();
                item.setAmount(leftover);
                contents[slot] = item;
            }
            remaining -= taking;
        }

        inventory.setStorageContents(contents);
    }

    public static boolean canFitAfterPayment(PlayerInventory inventory, Material paymentMaterial, int paymentAmount, List<ItemStack> incoming) {
        ItemStack[] simulated = cloneContents(inventory.getStorageContents());
        if (!removeMaterialFromContents(simulated, paymentMaterial, paymentAmount)) {
            return false;
        }
        return canFit(simulated, incoming);
    }

    public static int fitAmount(PlayerInventory inventory, Material material, long requested) {
        if (requested <= 0) {
            return 0;
        }

        ItemStack template = new ItemStack(material, 1);
        int maxStack = template.getMaxStackSize();
        long room = 0;

        for (ItemStack item : inventory.getStorageContents()) {
            if (isEmpty(item)) {
                room += maxStack;
            } else if (item.isSimilar(template) && item.getAmount() < maxStack) {
                room += maxStack - item.getAmount();
            }

            if (room >= requested) {
                return (int) Math.min(requested, Integer.MAX_VALUE);
            }
        }

        return (int) Math.min(room, Math.min(requested, Integer.MAX_VALUE));
    }

    public static List<ItemStack> splitMaterial(Material material, long amount) {
        List<ItemStack> stacks = new ArrayList<>();
        if (amount <= 0) {
            return stacks;
        }

        int maxStack = new ItemStack(material, 1).getMaxStackSize();
        long remaining = amount;
        while (remaining > 0) {
            int stackAmount = (int) Math.min(maxStack, remaining);
            stacks.add(new ItemStack(material, stackAmount));
            remaining -= stackAmount;
        }
        return stacks;
    }

    public static void giveStacks(PlayerInventory inventory, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            inventory.addItem(stack);
        }
    }

    public static void giveMaterial(PlayerInventory inventory, Material material, long amount) {
        giveStacks(inventory, splitMaterial(material, amount));
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] clone = new ItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            clone[i] = isEmpty(contents[i]) ? null : contents[i].clone();
        }
        return clone;
    }

    private static boolean removeMaterialFromContents(ItemStack[] contents, Material material, int amount) {
        int remaining = amount;
        for (int slot = 0; slot < contents.length; slot++) {
            if (remaining <= 0) {
                return true;
            }

            ItemStack item = contents[slot];
            if (isEmpty(item) || item.getType() != material) {
                continue;
            }

            int taking = Math.min(remaining, item.getAmount());
            int leftover = item.getAmount() - taking;
            if (leftover <= 0) {
                contents[slot] = null;
            } else {
                item.setAmount(leftover);
                contents[slot] = item;
            }
            remaining -= taking;
        }
        return remaining <= 0;
    }

    private static boolean canFit(ItemStack[] contents, List<ItemStack> incoming) {
        ItemStack[] simulated = cloneContents(contents);

        for (ItemStack incomingStack : incoming) {
            int remaining = incomingStack.getAmount();
            int maxStack = incomingStack.getMaxStackSize();

            for (ItemStack existing : simulated) {
                if (remaining <= 0) {
                    break;
                }
                if (!isEmpty(existing) && existing.isSimilar(incomingStack) && existing.getAmount() < maxStack) {
                    int add = Math.min(remaining, maxStack - existing.getAmount());
                    existing.setAmount(existing.getAmount() + add);
                    remaining -= add;
                }
            }

            for (int slot = 0; slot < simulated.length && remaining > 0; slot++) {
                if (isEmpty(simulated[slot])) {
                    int add = Math.min(remaining, maxStack);
                    ItemStack placed = incomingStack.clone();
                    placed.setAmount(add);
                    simulated[slot] = placed;
                    remaining -= add;
                }
            }

            if (remaining > 0) {
                return false;
            }
        }

        return true;
    }
}
