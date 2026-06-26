package com.pinnaclesmp.pinnacleshop.model;

import org.bukkit.Material;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class ShopData {
    private final LocationKey signLocation;
    private final Set<LocationKey> containerLocations;
    private final UUID ownerId;
    private final String ownerName;
    private Material sellMaterial;
    private int sellAmount;
    private Material priceMaterial;
    private int priceAmount;
    private long earnings;

    public ShopData(
            LocationKey signLocation,
            Set<LocationKey> containerLocations,
            UUID ownerId,
            String ownerName,
            Material sellMaterial,
            int sellAmount,
            Material priceMaterial,
            int priceAmount,
            long earnings
    ) {
        this.signLocation = signLocation;
        this.containerLocations = new HashSet<>(containerLocations);
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.sellMaterial = sellMaterial;
        this.sellAmount = sellAmount;
        this.priceMaterial = priceMaterial;
        this.priceAmount = priceAmount;
        this.earnings = earnings;
    }

    public LocationKey signLocation() {
        return signLocation;
    }

    public Set<LocationKey> containerLocations() {
        return Collections.unmodifiableSet(containerLocations);
    }

    public boolean addContainerLocation(LocationKey location) {
        return containerLocations.add(location);
    }

    public boolean hasContainerLocation(LocationKey location) {
        return containerLocations.contains(location);
    }

    public UUID ownerId() {
        return ownerId;
    }

    public String ownerName() {
        return ownerName;
    }

    public Material sellMaterial() {
        return sellMaterial;
    }

    public int sellAmount() {
        return sellAmount;
    }

    public Material priceMaterial() {
        return priceMaterial;
    }

    public int priceAmount() {
        return priceAmount;
    }

    public long earnings() {
        return earnings;
    }

    public boolean isConfigured() {
        return sellMaterial != null
                && priceMaterial != null
                && sellAmount > 0
                && priceAmount > 0;
    }

    public void configure(Material sellMaterial, int sellAmount, Material priceMaterial, int priceAmount) {
        this.sellMaterial = sellMaterial;
        this.sellAmount = sellAmount;
        this.priceMaterial = priceMaterial;
        this.priceAmount = priceAmount;
    }

    public void addEarnings(long amount) {
        earnings = Math.addExact(earnings, amount);
    }

    public void removeEarnings(long amount) {
        earnings = Math.max(0L, earnings - amount);
    }

    public boolean isOwner(UUID playerId) {
        return ownerId.equals(playerId);
    }
}
