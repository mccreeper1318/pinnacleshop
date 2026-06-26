package com.pinnaclesmp.pinnacleshop.model;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

public record LocationKey(String worldName, int x, int y, int z) {
    private static final String SEPARATOR = ";";

    public static LocationKey from(Block block) {
        return new LocationKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public Block block() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return world.getBlockAt(x, y, z);
    }

    public String raw() {
        return worldName + SEPARATOR + x + SEPARATOR + y + SEPARATOR + z;
    }

    public String encoded() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw().getBytes(StandardCharsets.UTF_8));
    }

    public static Optional<LocationKey> decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            String[] parts = raw.split(SEPARATOR, 4);
            if (parts.length != 4) {
                return Optional.empty();
            }
            return Optional.of(new LocationKey(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3])));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
