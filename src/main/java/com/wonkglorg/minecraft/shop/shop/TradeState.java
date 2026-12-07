package com.wonkglorg.minecraft.shop.shop;

import lombok.Getter;

public enum TradeState{
	/**
	 * Shop is fine to use
	 */
	OK(0, TradeStateClient.OK),
	/**
	 * Shop has no empty spaces left to accept exchange
	 */
	OVERFILLED(1, TradeStateClient.OVERFILLED),
	/**
	 * Shop has no stock
	 */
	EMPTY(2, TradeStateClient.EMPTY);
	
	@Getter
	private final int weight;
	
	@Getter
	private final TradeStateClient clientState;
	
	TradeState(int weight, TradeStateClient state) {
		this.weight = weight;
		this.clientState = state;
	}
	
	public static TradeState from(String value) {
		for(var state : TradeState.values()){
			if(state.toString().equalsIgnoreCase(value)){
				return state;
			}
		}
		return OK;
	}
}