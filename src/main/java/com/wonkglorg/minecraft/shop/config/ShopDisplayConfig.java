package com.wonkglorg.minecraft.shop.config;

import com.wonkglorg.minecraft.config.types.Config;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.config.display.DisplayDefinition;
import com.wonkglorg.minecraft.shop.config.display.GlassCaseDisplayDefinition;
import com.wonkglorg.minecraft.shop.config.display.ItemDisplayDefinition;
import com.wonkglorg.minecraft.shop.config.display.ItemFrameDisplayDefinition;
import com.wonkglorg.minecraft.shop.config.display.LargeItemDisplayDefinition;
import com.wonkglorg.minecraft.shop.config.display.NoneDisplayDefinition;
import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import lombok.Getter;
import org.bukkit.configuration.ConfigurationSection;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ShopDisplayConfig extends Config{
	
	/**
	 * The default display new shops spawn with
	 */
	@Getter
	private DisplayType displayTypeDefault;
	
	/**
	 * The cycling order of displays
	 */
	@Getter
	private DisplayType[] displayCycle;
	
	/**
	 * If the itemframe should glow on shop displays
	 */
	@Getter
	private boolean displayGlowingItemFrame;
	
	private final Map<DisplayType, DisplayDefinition> displayDefinitions = new ConcurrentHashMap<>();
	
	public ShopDisplayConfig() {
		super(ShopPlugin.getPlugin(), Path.of("shop-display-config.yml"));
		reload();
		for(var type : DisplayType.values()){
			switch(type) {
				case GLASS_CASE -> displayDefinitions.put(type, new GlassCaseDisplayDefinition());
				case NONE -> displayDefinitions.put(type, new NoneDisplayDefinition());
				case ITEM -> displayDefinitions.put(type, new ItemDisplayDefinition());
				case ITEM_FRAME -> displayDefinitions.put(type, new ItemFrameDisplayDefinition());
				case LARGE_ITEM -> displayDefinitions.put(type, new LargeItemDisplayDefinition());
			}
		}
	}
	
	public void reload() {
		displayTypeDefault = DisplayType.fromValue(getString("display.type"));
		List<String> cycle = getStringList("display.cycle");
		if(cycle.isEmpty()){
			for(DisplayType dt : DisplayType.values()){
				cycle.add(dt.name());
			}
		}
		
		displayCycle = new DisplayType[cycle.size()];
		for(int i = 0; i < cycle.size(); i++){
			displayCycle[i] = DisplayType.fromValue(cycle.get(i));
		}
		
		for(var displayType : DisplayType.values()){
			ConfigurationSection section = getConfigurationSection("display.definition." + displayType.toString().toUpperCase());
			displayDefinitions.get(displayType).reload(section);
		}
		
		displayGlowingItemFrame = getBoolean("display.glowing-item-frame");
	}
	
}
