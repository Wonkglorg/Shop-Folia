package com.wonkglorg.minecraft.shop.shop.transaction;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;

import static com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty.getAvailableItemFunds;
import static com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty.removeItem;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Item-currency transaction supporting optional condensed denominations.
 * Condensed currency is converted into base currency in the buyer's
 * inventory before the exact payment is transferred.
 */
public class ItemCurrencyTransaction extends ItemTransaction{
	
	private final List<CurrencyDenomination> condensedCurrencies;
	
	/**
	 * The validated conversion and payment plan.
	 * This will be set after {@link #canBuyerAcceptItems()} finishes evaluation
	 */
	private PaymentPlan paymentPlan;
	
	public ItemCurrencyTransaction(TransactionParty buyer,
								   TransactionParty seller,
								   int amount,
								   double price,
								   ItemStack tradedStack,
								   ItemStack currency,
								   List<CurrencyDenomination> condensedCurrencies) {
		//matcher is ALWAYS non fuzzy for item currencies, no deviation from the defined variant in the config
		super(buyer, seller, amount, price, tradedStack, currency, ItemStack::isSimilar);
		
		this.condensedCurrencies = condensedCurrencies == null ? List.of() : List.copyOf(condensedCurrencies);
	}
	
	@Override
	public double getBuyerAvailableFunds() {
		if(!usesCondensedCurrency()){
			return super.getBuyerAvailableFunds();
		}
		
		return buyer.getAvailableItemFunds(currency, condensedCurrencies);
	}
	
	@Override
	public boolean canBuyerAcceptItems() {
		paymentPlan = null;
		
		if(!usesCondensedCurrency()){
			return super.canBuyerAcceptItems();
		}
		
		if(buyerIsAdminShop){
			paymentPlan = new PaymentPlan(List.of(), (int) price);
			return true;
		}
		
		Inventory virtualInventory = buyer.createVirtualInventory();
		
		PaymentPlan plan = createPaymentPlan(buyer, virtualInventory, (int) price);
		
		if(plan == null){
			return false;
		}
		
		if(!applyConversions(buyer, virtualInventory, plan.denominationsToConvert())){
			return false;
		}
		
		//do not use the currencyMatcher here, physical currency is ALWAYS as defined in the config
		if(!removeItem(virtualInventory, currency, plan.basePayment(), currencyMatcher, buyer.isIncludeShulkerContents(), true).success()){
			return false;
		}
		
		if(amount > 0){
			ItemStack trade = tradedStack.clone();
			trade.setAmount(amount);
			
			if(!TransactionParty.addItem(virtualInventory, trade, buyer.isIncludeShulkerContents()).isEmpty()){
				return false;
			}
		}
		
		paymentPlan = plan;
		return true;
	}
	
	@Override
	public void execute() {
		if(!usesCondensedCurrency()){
			super.execute();
			return;
		}
		PaymentPlan plan = paymentPlan;
		
		//todo do I need a fallback to restore the failed transaction? Should never be able to happen anyways
		if(!buyerIsAdminShop){
			for(ItemStack denomination : plan.denominationsToConvert()){
				int count = denomination.getAmount();
				int convertedValue = Math.multiplyExact(getValueFromCondensedCurrency(denomination), count);
				
				int remaining = buyer.removeCurrencyItem(denomination, count, currencyMatcher).remaining();
				if(remaining != 0){
					throw new IllegalStateException("Validated condensed currency could not be removed");
				}
				
				buyer.addCurrencyItem(currency, convertedValue);
			}
			
			int basePayment = Math.toIntExact(plan.basePayment());
			if(basePayment > 0){
				int remaining = buyer.removeCurrencyItem(currency, basePayment, currencyMatcher).remaining();
				if(remaining != 0){
					throw new IllegalStateException("Validated base currency could not be removed");
				}
			}
		}
		
		if(amount > 0){
			var result = seller.removeItem(tradedStack, amount, itemMatcher);
			
			if(result.remaining() != 0){
				throw new IllegalStateException("Validated traded items could not be removed");
			}
			buyer.addItems(result);
		}
		
		if(!sellerIsAdminShop && plan.basePayment() > 0){
			seller.addCurrencyItem(currency, plan.basePayment());
		}
		
		paymentPlan = null;
	}
	
	/**
	 * Whether this transaction should use the condensed-currency path.
	 */
	private boolean usesCondensedCurrency() {
		return ShopPlugin.getPlugin().getSettingsConfig().isAllowUseCondensedCurrencyForShop() && !condensedCurrencies.isEmpty();
	}
	
	/**
	 * Creates a conversion plan using the available base currency first,
	 * followed by condensed denominations in the configured order.
	 * <br>
	 * The planner converts only enough condensed items to cover the
	 * shortfall. Any excess converted value remains as base currency.
	 */
	private PaymentPlan createPaymentPlan(TransactionParty party, Inventory inventory, int price) {
		if(price < 0){
			return null;
		}
		
		long availableBase = getAvailableItemFunds(inventory, currency, ItemStack::isSimilar, party.isIncludeShulkerContents());
		long shortfall = Math.max(0L, price - availableBase);
		
		List<ItemStack> conversions = new ArrayList<>();
		
		for(CurrencyDenomination denomination : condensedCurrencies){
			if(shortfall == 0){
				break;
			}
			
			int available = getAvailableItemFunds(inventory, denomination.item(), ItemStack::isSimilar, party.isIncludeShulkerContents());
			
			if(available <= 0){
				continue;
			}
			
			long value = denomination.value();
			
			long needed = 1 + (shortfall - 1) / value;
			
			int toConvert = (int) Math.min(available, needed);
			
			if(toConvert <= 0){
				continue;
			}
			
			ItemStack conversion = denomination.item().clone();
			conversion.setAmount(toConvert);
			
			conversions.add(conversion);
			
			long convertedValue = Math.multiplyExact(toConvert, value);
			
			shortfall = Math.max(0L, shortfall - convertedValue);
		}
		
		if(shortfall > 0){
			return null;
		}
		
		return new PaymentPlan(List.copyOf(conversions), price);
	}
	
	/**
	 * Simulates converting the selected denominations into base currency.
	 */
	private boolean applyConversions(TransactionParty party, Inventory inventory, List<ItemStack> conversions) {
		for(ItemStack denomination : conversions){
			int count = denomination.getAmount();
			
			if(!removeItem(inventory, denomination, count, ItemStack::isSimilar, party.isIncludeShulkerContents(), true).success()){
				return false;
			}
			
			long baseAmount = Math.multiplyExact(count, getValueFromCondensedCurrency(denomination));
			
			if(!addBaseCurrency(party, inventory, baseAmount)){
				return false;
			}
		}
		
		return true;
	}
	
	private int getValueFromCondensedCurrency(ItemStack item) {
		return condensedCurrencies.stream()
								  .filter(d -> d.item().isSimilar(item))
								  .mapToInt(CurrencyDenomination::value)
								  .findFirst()
								  .orElseThrow(() -> new IllegalArgumentException("Unknown condensed currency item: " + item));
	}
	
	/**
	 * Counts matching items in storage slots.
	 */
	private int countMatching(TransactionParty party, Inventory inventory, ItemStack item) {
		long total = 0;
		
		for(ItemStack stack : inventory.getStorageContents()){
			if(stack != null && stack.getAmount() > 0 && item.isSimilar(stack)){
				total += stack.getAmount();
			}
		}
		
		return Math.toIntExact(total);
	}
	
	/**
	 * Adds base currency to a virtual inventory in stack-sized chunks.
	 *
	 * @return false if any amount cannot fit.
	 */
	private boolean addBaseCurrency(TransactionParty party, Inventory inventory, long amount) {
		if(amount < 0){
			return false;
		}
		
		int maxStackSize = Math.max(1, currency.getMaxStackSize());
		
		while(amount > 0){
			int stackAmount = (int) Math.min(amount, maxStackSize);
			
			ItemStack stack = currency.clone();
			stack.setAmount(stackAmount);
			
			if(!TransactionParty.addItem(inventory, stack, party.isIncludeShulkerContents(), true).isEmpty()){
				return false;
			}
			
			amount -= stackAmount;
		}
		
		return true;
	}
	
	private record PaymentPlan(List<ItemStack> denominationsToConvert, int basePayment){
		private PaymentPlan {
			Objects.requireNonNull(denominationsToConvert);
		}
	}
	
	@Override
	public String toString() {
		return "ItemCurrencyTransaction{" +
			   "currency=" +
			   currency +
			   ", condensedCurrencies=" +
			   condensedCurrencies +
			   ", buyer=" +
			   buyer +
			   ", seller=" +
			   seller +
			   ", price=" +
			   price +
			   ", amount=" +
			   amount +
			   ", tradedStack=" +
			   tradedStack +
			   '}';
	}
}