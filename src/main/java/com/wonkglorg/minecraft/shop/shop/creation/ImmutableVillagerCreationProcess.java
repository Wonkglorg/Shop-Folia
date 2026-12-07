package com.wonkglorg.minecraft.shop.shop.creation;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;

import java.util.UUID;

public record ImmutableVillagerCreationProcess(Player player, boolean playerIsOperator, UUID playerUUID, UUID shopId, Location location,
											   Villager villager, boolean adminShop, boolean isFakeSign, boolean finishedInitialisation,
											   boolean isCancelled) implements ImmutableShopCreationProcess{}
