package com.wonkglorg.minecraft.shop.shop.creation.vendor.villager.trade;

import com.wonkglorg.minecraft.shop.shop.creation.ImmutableShopCreationProcess;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;

import java.util.UUID;

public record ImmutableVillagerTradeCreationProcess(Player player, boolean playerIsOperator, UUID playerUUID, UUID shopId, Location location,
													Villager villager, boolean adminShop, boolean isCancelled) implements ImmutableShopCreationProcess{}
