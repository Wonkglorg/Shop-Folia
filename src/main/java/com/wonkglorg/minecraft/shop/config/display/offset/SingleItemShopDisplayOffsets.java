package com.wonkglorg.minecraft.shop.config.display.offset;

import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;

public class SingleItemShopDisplayOffsets{
	@Getter
	private Offset singleContainerItemOffset;
	@Getter
	private Offset doubleContainerItemOffset;
	
	public void reload(ConfigurationSection section) {
		singleContainerItemOffset = new Offset(section.getConfigurationSection("single-container"));
		doubleContainerItemOffset = new Offset(section.getConfigurationSection("double-container"));
	}
}
