package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import org.bukkit.configuration.ConfigurationSection;

public class ItemFrameDisplayDefinition extends DisplayDefinition{
	public ItemFrameDisplayDefinition() {
		super(DisplayType.ITEM_FRAME);
	}
	
	public void reload(ConfigurationSection section) {
		//item frame display has no coordinates
		
	}
	
}