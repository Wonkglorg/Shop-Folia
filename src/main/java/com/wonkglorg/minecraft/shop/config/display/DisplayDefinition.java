package com.wonkglorg.minecraft.shop.config.display;

import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;

public abstract class DisplayDefinition{
	@Getter
	protected final DisplayType type;
	
	protected DisplayDefinition(DisplayType type) {
		this.type = type;
	}
	
	public abstract void reload(ConfigurationSection section);
}
