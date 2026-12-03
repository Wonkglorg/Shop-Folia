package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.config.display.offset.DoubleItemShopDisplayOffsets;
import com.wonkglorg.minecraft.shop.config.display.offset.SingleItemShopDisplayOffsets;
import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import org.bukkit.configuration.ConfigurationSection;

public abstract class MoveableDisplayDefinition extends DisplayDefinition{
	private final DoubleItemShopDisplayOffsets singleContainer = new DoubleItemShopDisplayOffsets();
	private final SingleItemShopDisplayOffsets doubleContainer = new SingleItemShopDisplayOffsets();
	
	protected MoveableDisplayDefinition(DisplayType type) {
		super(type);
	}
	
	public void readOffsets(ConfigurationSection section) {
		singleContainer.reload(section.getConfigurationSection("single-item-shop"));
		doubleContainer.reload(section.getConfigurationSection("double-item-shop"));
	}
}
