package com.wonkglorg.minecraft.shop.shop.vendor.chest;

import com.wonkglorg.minecraft.shop.TestBase;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.ShopTestable;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.transaction.ExpirienceTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.ItemCurrencyTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.VaultTransaction;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import org.junit.jupiter.api.Test;

public class SellShopTest extends TestBase implements ShopTestable{
	private final TradeType type = TradeType.SELL;
	private final int amount = 1;
	private final double price = 1.0;
	
	@Test
	public void canCreateShop() {
		ItemStack mainStack = new ItemStack(Material.STONE);
		var shop = createShop(type, price, amount, false, mainStack, null);
		assertSame(TradeType.SELL, shop.getTradeType());
		assertEquals(1, shop.getAmount());
		assertEquals(1.0, shop.getPrice());
		assertFalse(shop.isAdmin());
		assertEquals(mainStack, shop.getItemStack());
	}
	
	@Test
	public void testShopStates() {
		ItemStack mainStack = new ItemStack(Material.STONE);
		var shop = createShop(type, price, amount, false, mainStack, null);
		shop.updateStock();
		assertSame(TradeState.EMPTY, shop.getTradeState());
		shop.getInventory().addItem(mainStack);
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
		shop.getInventory().clear();
		//empty has priority over overfilled
		fillInventory(shop.getInventory(), Material.SADDLE);
		shop.updateStock();
		assertSame(TradeState.EMPTY, shop.getTradeState());
		shop.getInventory().removeItem(new ItemStack(Material.SADDLE, 1));
		shop.getInventory().addItem(new ItemStack(Material.STONE, 64));
		shop.updateStock();
		assertSame(TradeState.OVERFILLED, shop.getTradeState());
		shop.getInventory().removeItem(new ItemStack(Material.STONE, 63));
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
	}
	
	@Test
	public void testShopStatesAdmin() {
		ItemStack mainStack = new ItemStack(Material.STONE);
		var shop = createShop(type, price, amount, true, mainStack, null);
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
		shop.getInventory().addItem(createCurrencyStack(1));
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
		shop.getInventory().clear();
		//admin shops cannot be overfilled as they void the item
		fillInventory(shop.getInventory(), Material.SADDLE);
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
		shop.getInventory().removeItem(new ItemStack(Material.SADDLE, 1));
		shop.getInventory().addItem(createCurrencyStack(64));
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
		shop.getInventory().removeItem(createCurrencyStack(63));
		shop.updateStock();
		assertSame(TradeState.OK, shop.getTradeState());
	}
	
	@Test
	public void testTransactionTypesBasedOnSetCurrency() {
		ItemStack mainStack = new ItemStack(Material.STONE);
		var shop = createShop(type, price, amount, false, mainStack, null);
		setCurrencyType(CurrencyType.VAULT);
		var party = createTransactionParty();
		var transaction = shop.startTransaction(party, 1);
		assertSame(VaultTransaction.class, transaction.getClass());
		assertEquals(transaction.getSeller().getInventory(), shop.getInventory());
		assertEquals(amount, transaction.getAmount());
		assertEquals(price, transaction.getPrice());
		assertEquals(party, transaction.getBuyer());
		assertFalse(transaction.isBuyerIsAdminShop());
		assertFalse(transaction.isSellerIsAdminShop());
		
		setCurrencyType(CurrencyType.EXPERIENCE);
		transaction = shop.startTransaction(party, 1);
		assertSame(ExpirienceTransaction.class, transaction.getClass());
		assertEquals(transaction.getSeller().getInventory(), shop.getInventory());
		assertEquals(amount, transaction.getAmount());
		assertEquals(price, transaction.getPrice());
		assertEquals(party, transaction.getBuyer());
		assertFalse(transaction.isBuyerIsAdminShop());
		assertFalse(transaction.isSellerIsAdminShop());
		
		setCurrencyType(CurrencyType.ITEM);
		transaction = shop.startTransaction(party, 1);
		assertSame(ItemCurrencyTransaction.class, transaction.getClass());
		assertEquals(transaction.getSeller().getInventory(), shop.getInventory());
		assertEquals(amount, transaction.getAmount());
		assertEquals(price, transaction.getPrice());
		assertEquals(party, transaction.getBuyer());
		assertFalse(transaction.isBuyerIsAdminShop());
		assertFalse(transaction.isSellerIsAdminShop());
	}
}
