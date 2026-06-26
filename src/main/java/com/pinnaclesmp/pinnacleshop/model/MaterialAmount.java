package com.pinnaclesmp.pinnacleshop.model;

import org.bukkit.Material;

import java.util.Locale;

public record MaterialAmount(Material material, int amount) {
    public String materialId() {
        return material.name().toLowerCase(Locale.ROOT);
    }

    public String display() {
        return materialId() + " " + amount;
    }
}
