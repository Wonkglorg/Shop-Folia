package com.wonkglorg.minecraft.shop.shop.vendor.vilager;

import com.wonkglorg.minecraft.shop.dialogs.ShopSettingsDialogBuilder;
import com.wonkglorg.minecraft.shop.shop.MultiTradeShop;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.OUT_OF_STOCK_NOTIFICATION;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_COOLDOWN;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_LIMIT;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.TRANSACTION_NOTIFICATION;
import static net.kyori.adventure.text.Component.text;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Represents a villager shop. <br>
 * Villager shops are not real villagers and get sent to each client via packets.
 */
public class VillagerShop extends MultiTradeShop{
	
	protected VillagerShop(UUID id, long creationDate, UUID owner, boolean isAdmin, ShopType shopType, Location location) {
		super(id, creationDate, owner, isAdmin, shopType, location, null);
	}
	
	@Override
	public @Nullable ShopSettingsDialogBuilder buildSettingsDialog() {
		//@formatter:off
		return new ShopSettingsDialogBuilder(this)
				.title("Shop Settings")
				.description("Configure your shop settings below.")
				.bool(OUT_OF_STOCK_NOTIFICATION,text("Notify me when shop can't transact"))
				.bool(TRANSACTION_NOTIFICATION,text("Notify me about transactions"))
				.text(PURCHASE_LIMIT,text("Transaction limit (per Player)"))
				.text(PURCHASE_COOLDOWN,text("Transaction cooldown (seconds) per Player"));
		//@formatter:on
	}
	
	@Override
	public @NotNull ShopLoadResult loadFromRegionThread() {
		return ShopLoadResult.OK;
	}
}
