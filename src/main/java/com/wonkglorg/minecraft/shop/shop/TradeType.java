package com.wonkglorg.minecraft.shop.shop;

import lombok.Getter;

public enum TradeType{
	
	SELL(0),
	
	BUY(1),
	
	BARTER(2),
	
	GAMBLE(3);
	
	@Getter
	private final int weight;
	
	TradeType(int slot) {
		this.weight = slot;
	}
	
	@Override
	public String toString() {
		return switch(this) {
			case SELL -> "sell";
			case BUY -> "buy";
			case BARTER -> "barter";
			default -> "gamble";
		};
	}
	
	public static TradeType from(String input) {
		for(var value : TradeType.values()){
			if(value.toString().equalsIgnoreCase(input)){
				return value;
			}
		}
		return null;
	}
	
	public static TradeType typeFromString(String typeString) {
		if(typeString == null){
			return SELL;
		}
		if(typeString.contains("sell")){
			return TradeType.SELL;
		} else if(typeString.contains("buy")){
			return TradeType.BUY;
		} else if(typeString.contains("barter")){
			return TradeType.BARTER;
		} else {
			return TradeType.GAMBLE;
		}
	}
	
	public String getId() {
		return this.toString().toLowerCase();
	}
}