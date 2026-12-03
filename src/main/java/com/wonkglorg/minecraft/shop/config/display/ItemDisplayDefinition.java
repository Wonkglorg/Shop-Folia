package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import org.bukkit.configuration.ConfigurationSection;

public class ItemDisplayDefinition extends MoveableDisplayDefinition{
	
	public ItemDisplayDefinition() {
		super(DisplayType.ITEM);
	}
	
	public void reload(ConfigurationSection section) {
		readOffsets(section.getConfigurationSection("offsets"));
		
	}
}