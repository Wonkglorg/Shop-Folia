package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import org.bukkit.configuration.ConfigurationSection;

public class NoneDisplayDefinition extends DisplayDefinition{
	public NoneDisplayDefinition() {
		super(DisplayType.NONE);
	}
	
	@Override
	public void reload(ConfigurationSection section) {
		//NO-OP
	}
}
