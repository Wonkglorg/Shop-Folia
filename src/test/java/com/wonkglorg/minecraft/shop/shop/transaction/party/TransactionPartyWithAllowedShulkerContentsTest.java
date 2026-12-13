package com.wonkglorg.minecraft.shop.shop.transaction.party;

import com.wonkglorg.minecraft.shop.TestBase;
import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemStack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Test;

import java.util.List;

@SuppressWarnings("DataFlowIssue")
class TransactionPartyWithAllowedShulkerContentsTest extends TestBase{
	
	private TransactionParty createParty(boolean includeShulkers) {
		TransactionParty base = createTransactionParty();
		
		return new TransactionParty(logger,base.getPlayer(), base.getInventory(), includeShulkers);
	}
	
	@Test
	void availableFundsIncludeShulkerContents() {
		var party = createParty(true);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 32), new ItemStack(Material.STONE, 16)));
		
		int available = party.getAvailableItemFunds(new ItemStack(Material.STONE), ItemStack::isSimilar);
		
		assertEquals(48, available);
	}
	
	@Test
	void availableFundsIgnoreShulkerContentsWhenDisabled() {
		var party = createParty(false);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 32)));
		
		int available = party.getAvailableItemFunds(new ItemStack(Material.STONE), ItemStack::isSimilar);
		
		assertEquals(0, available);
	}
	
	@Test
	void availableFundsIncludeRegularAndShulkerItems() {
		var party = createParty(true);
		
		party.getInventory().setItem(0, new ItemStack(Material.STONE, 10));
		party.getInventory().setItem(1, createShulker(new ItemStack(Material.STONE, 20)));
		
		int available = party.getAvailableItemFunds(new ItemStack(Material.STONE), ItemStack::isSimilar);
		
		assertEquals(30, available);
	}
	
	@Test
	void removeItemsFromShulker() {
		var party = createParty(true);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 32)));
		
		var result = party.removeItem(new ItemStack(Material.STONE), 16, ItemStack::isSimilar);
		
		assertEquals(1, result.removedItems().size());
		assertEquals(16, result.removedItems().getFirst().amount());
		
		ShulkerBox shulker = getShulker(party.getInventory().getItem(0));
		
		assertEquals(16, shulker.getInventory().getItem(0).getAmount());
	}
	
	@Test
	void removeItemsFromRegularInventoryAndShulker() {
		var party = createParty(true);
		
		party.getInventory().setItem(0, new ItemStack(Material.STONE, 10));
		party.getInventory().setItem(1, createShulker(new ItemStack(Material.STONE, 20)));
		
		var result = party.removeItem(new ItemStack(Material.STONE), 15, ItemStack::isSimilar);
		
		assertEquals(15, result.removedItems().getFirst().amount());
		
		assertNull(party.getInventory().getItem(0));
		
		ShulkerBox shulker = getShulker(party.getInventory().getItem(1));
		
		assertEquals(15, shulker.getInventory().getItem(0).getAmount());
	}
	
	@Test
	void removeItemsFromSmallestStacksFirstAcrossShulkers() {
		var party = createParty(true);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 20)));
		
		party.getInventory().setItem(1, new ItemStack(Material.STONE, 5));
		
		party.getInventory().setItem(2, createShulker(new ItemStack(Material.STONE, 10)));
		
		party.removeItem(new ItemStack(Material.STONE), 12, ItemStack::isSimilar);
		
		assertNull(party.getInventory().getItem(1));
		
		ShulkerBox secondShulker = getShulker(party.getInventory().getItem(2));
		
		assertEquals(3, secondShulker.getInventory().getItem(0).getAmount());
		
		ShulkerBox firstShulker = getShulker(party.getInventory().getItem(0));
		
		assertEquals(20, firstShulker.getInventory().getItem(0).getAmount());
	}
	
	@Test
	void removalDoesNotModifyShulkerWhenDisabled() {
		var party = createParty(false);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 32)));
		
		var result = party.removeItem(new ItemStack(Material.STONE), 16, ItemStack::isSimilar);
		
		assertEquals(0, result.removedItems().size());
		
		ShulkerBox shulker = getShulker(party.getInventory().getItem(0));
		
		assertEquals(32, shulker.getInventory().getItem(0).getAmount());
	}
	
	@Test
	void removeItemsReturnsRemainingAmountWhenShulkerContentsInsufficient() {
		var party = createParty(true);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.STONE, 10)));
		
		var result = party.removeItem(new ItemStack(Material.STONE), 20, ItemStack::isSimilar);
		
		assertEquals(10, result.removedItems().getFirst().amount());
		
		ShulkerBox shulker = getShulker(party.getInventory().getItem(0));
		
		assertNull(shulker.getInventory().getItem(0));
	}
	
	@Test
	void availableCurrencyIncludesShulkerContents() {
		var party = createParty(true);
		
		ItemStack currency = new ItemStack(Material.DIAMOND);
		ItemStack condensedCurrency = new ItemStack(Material.DIAMOND_BLOCK);
		
		party.getInventory().setItem(0, createShulker(new ItemStack(Material.DIAMOND, 10), new ItemStack(Material.DIAMOND_BLOCK, 2)));
		
		var denominations = List.of(new CurrencyDenomination(condensedCurrency, 9));
		
		long available = party.getAvailableItemFunds(currency, denominations);
		
		assertEquals(28, available);
	}
}