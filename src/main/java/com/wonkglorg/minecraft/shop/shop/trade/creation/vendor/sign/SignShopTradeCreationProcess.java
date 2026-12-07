package com.wonkglorg.minecraft.shop.shop.trade.creation.vendor.sign;

import com.wonkglorg.minecraft.config.lang.LangRequest;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult;
import com.wonkglorg.minecraft.shop.shop.trade.creation.TradeCreationProcess;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractSignShop;
import net.kyori.adventure.text.Component;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class SignShopTradeCreationProcess extends TradeCreationProcess{
	public SignShopTradeCreationProcess(Player player, AbstractSignShop shop, TradeType type) {
		super(player, shop, type);
	}
	
	@Override
	public AbstractSignShop getShop() {
		return (AbstractSignShop) super.getShop();
	}
	
	/**
	 * Update the sign text once the first item is in it to be more responsive
	 */
	@Override
	public TradeCreationValidationResult setPrimaryItem(@NotNull ItemStack itemStack, @NotNull Player player) {
		var result = super.setPrimaryItem(itemStack, player);
		if(result == TradeCreationValidationResult.SUCCESS && type == TradeType.BARTER){
			updateSignText();
		}
		return result;
	}
	
	/**
	 * Gets the initialize context sign lines
	 */
	private static List<Component> getSignLines(SignShopTradeCreationProcess context) {
		List<Component> lines = new ArrayList<>(4);
		for(var i = 1; i < 5; i++){
			//@formatter:off
			LangRequest request = langManager().request("sign.text." + context.getType() + ".initialise." + i);
			
			if(context.getStack() != null){
				request.replace("%item%",() -> itemName(context.getStack(),FormatUse.SIGN));
			}else{
				request.replace("%item%","");
			}
			
			if(context.getSecondaryStack() != null){
				request.replace("%barter-item%",()->itemName(context.getSecondaryStack(),FormatUse.SIGN));
			}else{
				request.replace("%barter-item%","");
			}
			
			request.replace("%amount%",context.getAmount())
				   .replace("%stock-state%",OK)
				   .replace("%price%",TradeOffer.formatPrice(context.getPrice()))
				   .replace("%owner%",context.getPlayer().getName())
				   .replace("%stock%",0);
			lines.add(request.toSingleComponent());
			//@formatter:on
		}
		
		return lines;
	}
	
	public void updateSignText() {
		//schedule one tick later, otherwise sign change event can overwrite the text
		ShopPlugin.getPlugin().getFoliaLib().getScheduler().runAtLocationLater(shop.getLocation(), () -> {
			if(!(shop.getLocation().getBlock().getState() instanceof Sign currentSign)){
				return;
			}
			
			currentSign.setWaxed(true);
			
			SignSide side = currentSign.getSide(Side.FRONT);
			List<Component> lines = getSignLines(this);
			
			for(int i = 0; i < 4; i++){
				side.line(i, lines.get(i));
			}
			
			currentSign.update(true);
		}, 1);
	}
	
}
