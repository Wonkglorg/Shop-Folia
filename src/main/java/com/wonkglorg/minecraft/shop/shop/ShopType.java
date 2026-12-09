package com.wonkglorg.minecraft.shop.shop;

public enum ShopType{
	SIGN,
	VILLAGER;
	
	public static ShopType from(String input) {
		for(var value : ShopType.values()){
			if(value.toString().equalsIgnoreCase(input)){
				return value;
			}
		}
		return null;
	}
	
	public String getId() {
		return this.toString().toLowerCase();
	}
}
