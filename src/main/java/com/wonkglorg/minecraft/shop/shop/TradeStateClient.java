package com.wonkglorg.minecraft.shop.shop;

import lombok.Getter;

/**
 * The Shopstate specific to a player
 */
public enum TradeStateClient{
	/**
	 * Shop is fine to use
	 */
	OK(0),
	/**
	 * Shop has no empty spaces left to accept exchange
	 */
	OVERFILLED(1),
	/**
	 * Shop is currently on cooldown for the given player
	 */
	ON_COOLDOWN(2),
	/**
	 * User reached their limit for interactions with this shop
	 */
	LIMIT_REACHED(3),
	
	/**
	 * Shop has no stock
	 */
	EMPTY(4),
	/**
	 * If the user is banned from using the shop
	 */
	BANNED(5);
	
	public static TradeStateClient from(String value) {
		for(var state : TradeStateClient.values()){
			if(state.toString().equalsIgnoreCase(value)){
				return state;
			}
		}
		return OK;
	}
	@Getter
	private final int weight;
	
	TradeStateClient(int weight) {
		this.weight = weight;
	}
}