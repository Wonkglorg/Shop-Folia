package com.wonkglorg.minecraft.shop.config.display.offset;

import org.bukkit.configuration.ConfigurationSection;

public record Offset(double x, double y, double z){
	public Offset(ConfigurationSection section) {
		this(section.getDouble("x"), section.getDouble("y"), section.getDouble("z"));
	}
}