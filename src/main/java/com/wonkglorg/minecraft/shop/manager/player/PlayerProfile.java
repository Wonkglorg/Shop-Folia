package com.wonkglorg.minecraft.shop.manager.player;

import com.wonkglorg.minecraft.shop.Constants;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import static com.wonkglorg.minecraft.shop.manager.PlayerManager.loadFromFile;
import static com.wonkglorg.minecraft.shop.manager.PlayerManager.saveToFile;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.jetbrains.annotations.ApiStatus.Internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A players profile holding shop specific data
 */
public abstract class PlayerProfile{
	@Getter
	private final UUID uuid;
	@Getter
	protected final OfflinePlayer offlinePlayer;
	@Getter
	@Setter
	private boolean notifyTransaction;
	@Getter
	@Setter
	private boolean notifyStock;
	
	/**
	 * The Experience available to this player, if this profile belongs to an online player, this value is backed directly by the players exp and any modification to this profile will be reflected in their current experience
	 */
	@Getter
	protected int experience;
	
	@Getter
	private final Map<ShopType, List<AbstractShop>> ownedShops = new ConcurrentHashMap<>();
	
	private final Map<UUID, Integer> totalPurchasesPerShop = new ConcurrentHashMap<>();
	private final Map<UUID, Long> lastPurchaseTimePerShop = new ConcurrentHashMap<>();
	
	protected PlayerProfile(OfflinePlayer offlinePlayer) {
		for(var type : ShopType.values()){
			ownedShops.put(type, new ArrayList<>());
		}
		
		this.uuid = offlinePlayer.getUniqueId();
		this.offlinePlayer = offlinePlayer;
		for(var shop : getShops(offlinePlayer.getUniqueId())){
			ownedShops.get(shop.getType()).add(shop);
		}
		loadFromFile(this);
		shopDatabase().loadShopPurchaseStats(uuid, totalPurchasesPerShop, lastPurchaseTimePerShop);
	}
	
	/**
	 * Toggles owner notifications
	 *
	 * @return the value it toggled to
	 */
	public boolean toggleNotifyTransaction() {
		notifyTransaction = !notifyTransaction;
		saveToFile(this);
		return notifyTransaction;
	}
	
	/**
	 * Toggles stock notifications
	 *
	 * @return the value it toggled to
	 */
	public boolean toggleNotifyStock() {
		notifyStock = !notifyStock;
		saveToFile(this);
		return notifyStock;
	}
	
	public void removeExperienceAmount(int amount) {
		experience = Math.max(0, experience - amount);
		saveToFile(this);
	}
	
	public void addExperienceAmount(int amount) {
		experience += amount;
		saveToFile(this);
	}
	
	/**
	 * Creates a profile of an online player
	 */
	public static OnlinePlayerProfile online(Player player) {
		return new OnlinePlayerProfile(player);
	}
	
	/**
	 * Creates a profile of an offline player
	 */
	public static OfflinePlayerProfile offline(OfflinePlayer offlinePlayer) {
		return new OfflinePlayerProfile(offlinePlayer);
	}
	
	/**
	 * If the user either has the operator permission or is op, giving them full access to all features of the plugin
	 */
	public static boolean isOperator(Permissible player) {
		return player.isOp() || player.hasPermission(Constants.SHOP_PERMISSION_OPERATOR);
	}
	
	/**
	 * If the player is allowed to create admin shops
	 */
	public static boolean isAllowedToCreateAdminShop(Permissible player) {
		return isOperator(player);
	}
	
	/**
	 * If the user is allowed to create a shop of any type, to find out what specific type they can create use {@link #isAllowedToCreateShop(Permissible, ShopType)} instead
	 */
	public static boolean isAllowedToCreateShop(Permissible player) {
		return hasActionPermission("shop.create", player) || isOperator(player);
	}
	
	/**
	 * If the user is allowed to create a shop of this type, this does NOT enforce shop build limit
	 */
	public static boolean isAllowedToCreateShop(Permissible player, ShopType type) {
		return hasActionPermission("shop.create", player, type) || isAllowedToCreateShop(player);
	}
	
	/**
	 * If the user is allowed to use any of the shop types, to find out what specific type they can use, use {@link #isAllowedToUseShop(Permissible, ShopType)} instead
	 */
	public static boolean isAllowedToUseShop(Permissible player) {
		return hasActionPermission("shop.use", player) || isOperator(player);
	}
	
	/**
	 * If the user is allowed to use a shop of this type
	 */
	public static boolean isAllowedToUseShop(Permissible player, ShopType type) {
		return hasActionPermission("shop.use", player, type) || isAllowedToUseShop(player);
	}
	
	/**
	 * If the user is allowed to destroy any of the shop types, to find out what specific type they can destroy, use {@link #isAllowedToDestroyShop(Permissible, ShopType)} instead
	 */
	public static boolean isAllowedToDestroyShop(Permissible player) {
		return hasActionPermission("shop.destroy", player) || isOperator(player);
	}
	
	/**
	 * If the user is allowed to use a shop of this type
	 */
	public static boolean isAllowedToDestroyShop(Permissible player, ShopType type) {
		return hasActionPermission("shop.destroy", player, type) || isAllowedToDestroyShop(player);
	}
	
	/**
	 * If the user is allowed to destroy someone else's shop
	 */
	public static boolean isAllowedToDestroyShopOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.destroy.other");
	}
	
	/**
	 * If the user is allowed to open someone else's shop
	 */
	public static boolean isAllowedToOpenShopOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.open.other");
	}
	
	/**
	 * If the user is allowed to cycle shop displays of their own shops
	 */
	public static boolean isAllowedToCycleDisplay(Permissible player) {return isOperator(player) || player.hasPermission("shop.setdisplay");}
	
	/**
	 * If the user is allowed to cycle shop displays of other players shops
	 */
	public static boolean isAllowedToCycleDisplayOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.setdisplay.other");
	}
	
	/**
	 * If the user is allowed to view their own shop transaction history
	 */
	public static boolean isAllowedToViewShopTransactions(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.transactions");
	}
	
	/**
	 * If the user is allowed to view another players shop transaction history
	 */
	public static boolean isAllowedToViewShopTransactionsOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.transactions.other");
	}
	
	/**
	 * If the user is allowed to change the settings of their own shop
	 */
	public static boolean isAllowedToChangeSettings(Permissible player) {return isOperator(player) || player.hasPermission("shop.settings");}
	
	/**
	 * If the user is allowed to change the settings of another players shop
	 */
	public static boolean isAllowedToChangeSettingsOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.settings.other");
	}
	
	/**
	 * If the user is allowed to change the list of banned players for their own shop
	 */
	public static boolean isAllowedToChangeShopBans(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.ban");
		
	}
	
	/**
	 * If the user is allowed to change the list of banned players for another player's shop
	 */
	public static boolean isAllowedToChangeShopBansOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.ban.other");
	}
	
	/**
	 * If the user is allowed to change the list of trusted players for their own shop
	 */
	public static boolean isAllowedToChangeTrustShops(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.trust");
	}
	
	/**
	 * If the user is allowed to change the list of trusted players for their another player's shop
	 */
	public static boolean isAllowedToChangeTrustShopsOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.trust.other");
	}
	
	/**
	 * If the user is can bypass being banned from a shop
	 */
	public static boolean canBypassBan(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.ban.bypass");
	}
	
	private static boolean hasActionPermission(String permissionBase, Permissible player) {
		if(isOperator(player)){
			return true;
		}
		if(player.hasPermission(permissionBase)){
			return true;
		}
		
		for(ShopType shopType : ShopType.values()){
			if(player.hasPermission(permissionBase + "." + shopType.toString().toLowerCase())){
				return true;
			}
		}
		return false;
	}
	
	private static boolean hasActionPermission(String permissionBase, Permissible player, ShopType type) {
		if(isOperator(player)){
			return true;
		}
		if(player.hasPermission(permissionBase)){
			return true;
		}
		
		return player.hasPermission(permissionBase + "." + type.toString().toLowerCase());
	}
	
	/**
	 *
	 * @param player the player to check.
	 * @return all shop types the player is allowed to build
	 */
	public static List<ShopType> getBuildableShopTypes(Permissible player) {
		List<ShopType> typeList = new ArrayList<>(Arrays.asList(ShopType.values()));
		if(isOperator(player)){
			return typeList;
		} else {
			typeList.remove(ShopType.GAMBLE);
		}
		
		if(player.hasPermission("shop.create")){
			return typeList;
		}
		
		typeList.removeIf(type -> !player.hasPermission("shop.create." + type.toString()));
		return typeList;
	}
	
	/**
	 * @param player the player to check for
	 * @return how many shops the player can build total (does not take already built shops into account)
	 */
	public static int getShopBuildLimit(Permissible player) {
		if(player.isOp()){
			return 99999;
		}
		int baseBuildLimit = 0;
		int extraBuildLimit = 0;
		Set<PermissionAttachmentInfo> permissions = player.getEffectivePermissions();
		
		// calculate base buildlimit permission first (highest number)
		for(PermissionAttachmentInfo permInfo : permissions){
			String perm = permInfo.getPermission();
			// Skip if not a shop permission
			if(!perm.startsWith("shop.")){
				continue;
			}
			
			// If it's a base build limit permission, parse the number
			int value;
			try{
				value = Integer.parseInt(perm.substring(perm.lastIndexOf(".") + 1));
			} catch(NumberFormatException _){
				continue;
			}
			if(perm.startsWith("shop.buildlimit.")){
				if(value > baseBuildLimit){
					baseBuildLimit = value;
				}
			}
			
			// If it's an extra build limit permission, parse the number
			else if(perm.startsWith("shop.buildlimitextra.")){
				extraBuildLimit += value;
				
			}
		}
		return baseBuildLimit + extraBuildLimit;
	}
	
	/**
	 * Get all shops this player owns
	 */
	public static List<AbstractShop> getShops(UUID uuid) {
		return shopManager().getShops(uuid);
	}
	
	@Internal
	public void setExperience(int experience) {
		this.experience = experience;
	}
	
	public void recordPurchase(UUID shopId, long timestamp, int multiplier) {
		totalPurchasesPerShop.merge(shopId, multiplier, Integer::sum);
		lastPurchaseTimePerShop.put(shopId, timestamp);
	}
	
	public int getPurchaseCount(AbstractShop shop) {
		return totalPurchasesPerShop.getOrDefault(shop.getId(), 0);
	}
	
	public long getLastPurchaseTime(AbstractShop abstractShop) {
		return lastPurchaseTimePerShop.getOrDefault(abstractShop.getId(), 0L);
	}
}
