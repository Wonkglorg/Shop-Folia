package com.wonkglorg.minecraft.shop.shop.creation;

import com.wonkglorg.minecraft.config.LangManager;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.listener.vendor.sign.ShopSignListener;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.getShopBuildLimit;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.DIMENSION_BLACKLIST;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.INSUFFICIENT_FUNDS;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.LACKS_ADMIN_CREATION_PERMISSION;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.LACKS_CREATION_PERMISSION;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.NO_DATA;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.SHOP_LIMIT_REACHED;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.SUCCESS;
import com.wonkglorg.minecraft.shop.shop.transaction.party.PlayerTransactionParty;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A shop currently in creation process and not finished being setup yet
 */
public abstract class ShopCreationProcess{
	protected final ShopType shopType;
	protected final LangManager lang;
	protected final ShopManager shopManager;
	@Getter
	protected final Player player;
	/**
	 * If the player creating the shop is an operator
	 */
	protected final boolean playerIsOperator;
	@Getter
	protected final UUID playerUUID;
	/**
	 * The id of the shop when created
	 */
	@Getter
	protected final UUID shopId;
	
	/**
	 * The location where the shop creation is happening
	 */
	@Getter
	protected final Location location;
	
	/**
	 * The shop is an admin shop
	 */
	@Getter
	protected boolean adminShop = false;
	
	@Getter
	protected boolean finishedInitialisation = false;
	@Getter
	protected boolean isCancelled;
	
	/**
	 * If the data has been read in by the inheriting child class
	 */
	protected boolean hasData = false;
	
	protected ShopCreationProcess(@NotNull Player player, Location location, ShopType shopType) {
		this.shopType = shopType;
		this.player = player;
		this.location = location;
		this.playerUUID = player.getUniqueId();
		this.shopId = UUID.randomUUID();
		this.playerIsOperator = PlayerProfile.isOperator(player);
		lang = langManager();
		shopManager = shopManager();
	}
	
	public abstract ImmutableShopCreationProcess toImmutableProgress();
	
	/**
	 * Verifies if the shop creation process can be completed based on the provided data, this does not verify the data up to the creation of this object previously relevant data needs to be verified before this object was created example in {@link ShopSignListener#onShopCreation(SignChangeEvent)}
	 */
	public CreationValidationResult validateProcess() {
		if(!hasData){
			logger().debug("Player can't fulfill creation requirements");
			return NO_DATA;
		}
		if(playerIsOperator){
			logger().debug("Player is op, skipping creation check");
			return SUCCESS;
		}
		
		if(adminShop && !PlayerProfile.isAllowedToCreateAdminShop(player)){
			logger().debug("Player tried building an admin shop but lacks permission to do so");
			return LACKS_ADMIN_CREATION_PERMISSION;
		}
		
		if(!isAllowedInDimension()){
			logger().debug("Dimension check failed");
			return DIMENSION_BLACKLIST;
		}
		
		int numberOfShops = shopManager.getNumberOfShops(player.getUniqueId());
		int buildPermissionNumber = getShopBuildLimit(player);
		if(numberOfShops >= buildPermissionNumber){
			logger().debug("Player exceeds shop build limit has %s out of allowed %s".formatted(numberOfShops, buildPermissionNumber));
			return SHOP_LIMIT_REACHED;
		}
		//if players must pay to create shops, check that they have enough money first
		if(shopType == ShopType.SIGN){
			double cost = ShopPlugin.getPlugin().getSignShopConfig().getCreationCost();
			if(cost > 0 && new PlayerTransactionParty(player).getAvailableFunds(ShopPlugin.getPlugin().getItemConfig().getCurrencyItem(),
					ItemStack::isSimilar) < cost){
				logger().debug("Player lacks funds to cover create shop costs");
				return INSUFFICIENT_FUNDS;
			}
		}
		
		if(!PlayerProfile.isAllowedToCreateShop(player, shopType)){
			logger().debug("Player lacks permission to create shop of type " + shopType);
			return LACKS_CREATION_PERMISSION;
		}
		return validate();
	}
	
	/**
	 * @return If the shop can be created in this world
	 */
	protected boolean isAllowedInDimension() {
		return !ShopPlugin.getPlugin().getSettingsConfig().getWorldBlackList().contains(location.getWorld().getName());
	}
	
	/**
	 * Creates a new abstract shop from all the data provided, this does not register the shop use {@link com.wonkglorg.minecraft.shop.manager.ShopManager#registerShop(AbstractShop)}to register and save the shop into the database
	 */
	public abstract AbstractShop createShop();
	
	/**
	 * The final validation step that runs after {@link #validateProcess()} and should return validation specific results
	 */
	protected abstract CreationValidationResult validate();
}
