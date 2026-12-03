package com.wonkglorg.minecraft.shop.config.display.offset;

import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;

public class DoubleItemShopDisplayOffsets{
	@Getter
	private Offset singleContainerItemOneOffset;
	@Getter
	private Offset singleContainerItemTwoOffset;
	@Getter
	private Offset doubleContainerItemOneOffset;
	@Getter
	private Offset doubleContainerItemtwoOffset;
	
	public void reload(ConfigurationSection section) {
		singleContainerItemOneOffset = new Offset(section.getConfigurationSection("single-container.first"));
		singleContainerItemTwoOffset = new Offset(section.getConfigurationSection("single-container.second"));
		doubleContainerItemOneOffset = new Offset(section.getConfigurationSection("double-container.first"));
		doubleContainerItemtwoOffset = new Offset(section.getConfigurationSection("double-container.second"));
	}
}
