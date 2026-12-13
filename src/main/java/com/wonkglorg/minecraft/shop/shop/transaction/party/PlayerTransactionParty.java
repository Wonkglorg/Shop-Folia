package com.wonkglorg.minecraft.shop.shop.transaction.party;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import org.bukkit.entity.Player;

/**
 * A party represented by a player directly
 */
public class PlayerTransactionParty extends TransactionParty{
	
	public PlayerTransactionParty(Player player) {
		super(ShopPlugin.logger(),player, player.getInventory(), false);
	}
	
	@Override
	public String toString() {
		return "PlayerTransactionParty{uuid=" + player.getUniqueId() + ", name=" + player.getName() + '}';
	}
}
