package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import org.bukkit.configuration.ConfigurationSection;

public class LargeItemDisplayDefinition extends MoveableDisplayDefinition{
	public LargeItemDisplayDefinition() {
		super(DisplayType.LARGE_ITEM);
	}
	
	public void reload(ConfigurationSection section) {
		readOffsets(section.getConfigurationSection("offsets"));
		
	}
}