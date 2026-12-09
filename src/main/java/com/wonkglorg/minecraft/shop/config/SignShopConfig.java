package com.wonkglorg.minecraft.shop.config;

import com.wonkglorg.minecraft.config.types.Config;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.shop.ShopAction;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.sign.SignCreationLayoutParser;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.ShopChestClickType;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.display.DisplayType;
import lombok.Getter;
import org.bukkit.Material;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SignShopConfig extends Config{
	
	/**
	 * If sneaking is required to destroy a shop
	 */
	@Getter
	private boolean destroyShopRequiresSneak;
	
	/**
	 * What containers are valid shop containers
	 */
	@Getter
	private Set<Material> enabledContainers = new HashSet<>();
	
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
	/**
	 * If the shop sign should be made glowing
	 */
	@Getter
	private boolean signGlowingSignText;
	/**
	 * If the shop sign should be auto waxed
	 */
	@Getter
	private boolean signWaxed;
	
	/**
	 * Mappings for actions on a shop
	 */
	@Getter
	private Map<ShopChestClickType, ShopAction> clickTypeActionMap = new EnumMap<>(ShopChestClickType.class);
	
	/**
	 * If {@link ShopAction#VIEW_DETAILS} should also print out the shop history for owners
	 */
	@Getter
	private boolean printHistoryWithShopInfo;
	
	/**
	 * The currency cost when creating a sign shop
	 */
	@Getter
	private double creationCost;
	/**
	 * The currency cost when destroying a sign shop
	 */
	@Getter
	private double destructionCost;
	
	/**
	 * Play sounds on shop interactions
	 */
	@Getter
	private boolean playSounds;
	/**
	 * Play particle effects on shop interactions
	 */
	@Getter
	private boolean playEffects;
	
	public SignShopConfig() {
		super(ShopPlugin.getPlugin(), Path.of("sign-shop-config.yml"));
		reload();
	}
	
	public void reload() {
		silentLoad();
		
		enabledContainers.clear();
		for(String materialString : getStringList("enabled-containers")){
			try{
				enabledContainers.add(Material.valueOf(materialString));
			} catch(IllegalArgumentException _){
				logger().warning("Invalid container material config definition " + materialString);
			}
		}
		
		creationCost = getDouble("cost.create");
		destructionCost = getDouble("cost.destroy");
		
		playSounds = getBoolean("play-sounds");
		playEffects = getBoolean("play-effects");
		
		destroyShopRequiresSneak = getBoolean("destroy-shop-requires-sneak");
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
		displayGlowingItemFrame = getBoolean("display.glowing-item-frame");
		signGlowingSignText = getBoolean("sign.glowing-sign-text");
		signWaxed = getBoolean("sign.waxed-sign");
		
		for(var action : getStringList("mappings.transact-with-shop")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.TRANSACT);
		}
		for(var action : getStringList("mappings.transact-with-shop-full-stack")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.TRANSACT_FULL_STACK);
		}
		
		for(var action : getStringList("mappings.view-shop-details")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.VIEW_DETAILS);
		}
		for(var action : getStringList("mappings.cycle-shop-display")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.CYCLE_DISPLAY);
		}
		for(var action : getStringList("mappings.open-shop-settings")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.OPEN_SETTINGS);
		}
		
		printHistoryWithShopInfo = getBoolean("print-history-with-shop-details");
		
		SignCreationLayoutParser.reload(getConfigurationSection("creation-layout"));
	}
	
	public ShopAction getShopAction(ShopChestClickType type) {
		return clickTypeActionMap.get(type);
	}
}
