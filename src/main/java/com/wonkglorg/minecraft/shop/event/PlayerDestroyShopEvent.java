package com.wonkglorg.minecraft.shop.event;

import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

public class PlayerDestroyShopEvent extends Event implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    @Getter
    private Player player;
    @Getter
    private AbstractChestShop shop;
    private boolean cancelled;

    public PlayerDestroyShopEvent(Player p, AbstractChestShop s) {
        player = p;
        shop = s;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
	
	public @NonNull HandlerList getHandlers() {
        return handlers;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean set) {
        cancelled = set;
    }
}
