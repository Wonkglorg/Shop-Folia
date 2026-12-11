package com.wonkglorg.minecraft.shop.event;

import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jspecify.annotations.NonNull;

public class PlayerDestroyShopEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    @Getter
    private AbstractSignShop shop;
    private boolean cancelled;

    public PlayerDestroyShopEvent(Player p, AbstractSignShop s) {
	    super(p);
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
