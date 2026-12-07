package com.wonkglorg.minecraft.shop.shop.creation;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.UUID;

public interface ImmutableShopCreationProcess{
	
	Player player();
	
	boolean playerIsOperator();
	
	UUID playerUUID();
	
	UUID shopId();
	
	Location location();
	
	boolean adminShop();
	
	boolean isCancelled();
	
	boolean finishedInitialisation();
	
}
