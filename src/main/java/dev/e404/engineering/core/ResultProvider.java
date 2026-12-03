package dev.e404.engineering.core;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Turns a finished blueprint into an item. Register new kinds (mechanisms, items...) with EngineeringPlugin#results(). */
@FunctionalInterface
public interface ResultProvider {
    ItemStack create(Blueprints.Blueprint blueprint, UUID owner);
}
