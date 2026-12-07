package com.wonkglorg.minecraft.shop.shop.vendor.chest.settings;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Settings each {@link AbstractChestShop} can define
 */
public final class Settings{
	public static final Map<String, Setting<?>> ALL_SETTINGS = new ConcurrentHashMap<>();
	
	private Settings() {
		//DATA STORAGE CLASS
	}
	
	/**
	 * Cooldown applied after each purchase (per player)
	 */
	public static final Setting<Long> PURCHASE_COOLDOWN = new Setting<>("purchase_cooldown",
			Long.class,
			Long::parseLong,
			shopSettings()::getTransactionCooldownDefault,
			shopSettings()::isTransactionCooldownEnabled);
	/**
	 * Limit on how often a player can buy from this shop before permanently being unavailable
	 */
	public static final Setting<Integer> PURCHASE_LIMIT = new Setting<>("purchase_limit",
			Integer.class,
			Integer::parseInt,
			shopSettings()::getTransactionLimitDefault,
			shopSettings()::isTransactionLimitEnabled);
	/**
	 * If the shop should inform the shop owner if it is out of stock
	 */
	public static final Setting<Boolean> OUT_OF_STOCK_NOTIFICATION = new Setting<>("out_of_stock_notification",
			Boolean.class,
			Boolean::parseBoolean,
			shopSettings()::isOutOfStockNotificationDefault,
			shopSettings()::isOutOfStockNotificationEnabled);
	/**
	 * If the shop owner should be notified about this shop doing transaction
	 */
	public static final Setting<Boolean> TRANSACTION_NOTIFICATION = new Setting<>("transaction_notification",
			Boolean.class,
			Boolean::parseBoolean,
			shopSettings()::isTransactionNotificationDefault,
			shopSettings()::isTransactionNotificationEnabled);
	
	/**
	 * If shops should auto update custom item definitions made by other plugins such as "Nexo Items"
	 */
	public static final Setting<Boolean> ITEM_UPDATER = new Setting<>("item_updater",
			Boolean.class,
			Boolean::parseBoolean,
			shopSettings()::isCustomItemUpdaterDefault,
			shopSettings()::isCustomItemUpdaterEnabled);
	
	
	/**
	 * If shop should condense its currency to allow for more space inside the shop before being overfilled
	 */
	public static final Setting<Boolean> CONDENSE_CURRENCY = new Setting<>("condense_currency",
			Boolean.class,
			Boolean::parseBoolean,
			shopSettings()::isCondenseCurrencyDefault,
			shopSettings()::isCondenseCurrencyEnabled);
	
	private static SettingsConfig.ShopSettings shopSettings() {
		return ShopPlugin.getPlugin().getSettingsConfig().getShopSettings();
	}
}