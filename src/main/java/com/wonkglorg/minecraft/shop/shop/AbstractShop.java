package com.wonkglorg.minecraft.shop.shop;

import com.wonkglorg.minecraft.shop.AdminOfflinePlayer;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import lombok.Getter;
import lombok.Setter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.text.DecimalFormat;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public abstract class AbstractShop{
	/**
	 * Static reference used for all admin shop owners
	 */
	public static final AdminOfflinePlayer adminOfflinePlayer = new AdminOfflinePlayer();
	/**
	 * Decimal Format for prices
	 */
	public static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("0.##");
	
	/**
	 * The shops unique identifier
	 */
	@Getter
	protected final UUID id;
	
	/**
	 * The millisecond time of the shops creation
	 */
	@Getter
	@Setter
	protected long creationDate;
	
	/**
	 * If the shop needs to be saved to the db due to changed values
	 */
	@Setter
	protected boolean needsSave = false;
	/**
	 * Has the shop been fully loaded via {@link #load()}
	 */
	@Getter
	protected boolean isLoaded = false;
	
	/**
	 * Shop owners uuid
	 */
	protected UUID owner;
	
	/**
	 * If the shop is considered an admin shop
	 */
	@Getter
	protected boolean isAdmin;
	
	/**
	 * If the shop is currently performing a transaction
	 */
	@Getter
	protected boolean isPerformingTransaction;
	
	/**
	 * The UUID of every user that is banned from using this shop
	 */
	@Getter
	protected final Set<UUID> bannedPlayers = new HashSet<>();
	
	/**
	 * What players are trusted at this shop
	 */
	@Getter
	protected final Set<UUID> trustedPlayers = new HashSet<>();
	
	public AbstractShop(UUID id, long creationDate) {
		this.id = id;
		this.creationDate = creationDate;
	}
	
	public abstract @NotNull CompletableFuture<@NotNull ShopLoadResult> load();
	
	public abstract @NotNull ShopLoadResult loadFromRegionThread();
	
	public abstract boolean isChunkLoaded();
	
	/**
	 * @return If the player has trust at this shop
	 */
	public boolean isTrusted(UUID player) {
		return trustedPlayers.contains(player);
	}
	
	public boolean isOwner(UUID player) {
		return owner.equals(player);
	}
	
	/**
	 * @return the player object of the shop owner or if the shop is an admin shop {@link AdminOfflinePlayer}
	 */
	public @NotNull OfflinePlayer getOwner() {
		if(isAdmin){
			return adminOfflinePlayer;
		}
		return Bukkit.getOfflinePlayer(this.owner);
	}
	
	/**
	 * @return the uuid of the owner
	 */
	public @NotNull UUID getOwnerUUID() {
		return owner;
	}
	
	/**
	 * @return the raw string name of the shop
	 */
	public @NotNull String getOwnerName() {
		if(this.isAdmin){
			return "admin";
		}
		return PlayerNameCache.getName(this.owner);
	}
	
	/**
	 * @return the formatted name of the shop owner based on the configs definition
	 */
	public @NotNull Component getOwnerNameFormatted() {
		if(this.isAdmin){
			//noinspection UnknownLangKey
			return langManager().request("placeholders.server-display-name").toSingleComponent();
		}
		//noinspection UnknownLangKey
		return MiniMessage.miniMessage().deserialize(langManager().request("placeholders.shop-owner-name-color").toSingleStringResult() +
													 PlayerNameCache.getName(this.getOwnerUUID()));
	}
}
