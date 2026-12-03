package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import org.bukkit.configuration.ConfigurationSection;

public class GlassCaseDisplayDefinition extends MoveableDisplayDefinition{
	
	public GlassCaseDisplayDefinition() {
		super(DisplayType.GLASS_CASE);
	}
	
	public void reload(ConfigurationSection section) {
		readOffsets(section.getConfigurationSection("offsets"));
		
	}
}