package com.wonkglorg.minecraft.shop.dialogs;

import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.settings.Setting;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ShopSettingsDialogBuilder{
	
	private final AbstractShop shop;
	private final List<DialogInput> inputs = new ArrayList<>();
	private final List<SettingEntry<?>> settings = new ArrayList<>();
	
	private Component title = Component.text("Settings");
	private Component description = Component.empty();
	private Component saveButton = Component.text("Save");
	
	private int inputWidth = 200;
	
	public ShopSettingsDialogBuilder(AbstractShop shop) {
		this.shop = Objects.requireNonNull(shop);
	}
	
	public ShopSettingsDialogBuilder title(String title) {
		this.title = Component.text(title);
		return this;
	}
	
	public ShopSettingsDialogBuilder description(String description) {
		this.description = Component.text(description);
		return this;
	}
	
	public ShopSettingsDialogBuilder saveButton(String label) {
		this.saveButton = Component.text(label);
		return this;
	}
	
	/**
	 * Registers a boolean setting.
	 */
	public ShopSettingsDialogBuilder bool(Setting<Boolean> setting) {
		return bool(setting, Component.text(setting.getKey()));
	}
	
	public ShopSettingsDialogBuilder bool(Setting<Boolean> setting, Component label) {
		return this.<Boolean>component(setting,
				value -> DialogInput.bool(setting.getKey(), label, value, "On", "Off"),
				view -> view.getBoolean(setting.getKey()));
	}
	
	/**
	 * Registers a text input with a pre parsing validator.
	 */
	public <T> ShopSettingsDialogBuilder text(Setting<T> setting, Component label, Predicate<String> validator) {
		return component(setting, value -> DialogInput.text(setting.getKey(), 200, label, true, String.valueOf(value), 64, null), view -> {
			String raw = view.getText(setting.getKey());
			
			if(raw == null || !validator.test(raw)){
				return null;
			}
			
			try{
				return setting.parse(raw);
			} catch(RuntimeException exception){
				return null;
			}
		});
	}
	
	/**
	 * Registers a text input.
	 */
	public <T> ShopSettingsDialogBuilder text(Setting<T> setting, Component label) {
		return text(setting, label, s -> true);
	}
	
	/**
	 * Registers a numeric slider.
	 */
	public <T extends Number> ShopSettingsDialogBuilder slider(Setting<T> setting,
															   Component label,
															   float min,
															   float max,
															   float step,
															   Function<Float, T> fromSlider,
															   Function<T, Float> toSlider) {
		return component(setting, value -> DialogInput.numberRange(setting.getKey(), label, min, max)
													  .width(inputWidth)
													  .step(step)
													  .initial(toSlider.apply(value))
													  .build(), view -> {
			Float value = view.getFloat(setting.getKey());
			return value == null ? null : fromSlider.apply(value);
		});
	}
	
	public <T extends Number> ShopSettingsDialogBuilder slider(Setting<T> setting,
															   float min,
															   float max,
															   float step,
															   Function<Float, T> fromSlider,
															   Function<T, Float> toSlider) {
		return slider(setting, Component.text(setting.getKey()), min, max, step, fromSlider, toSlider);
	}
	
	/**
	 * Registers a setting with a custom component.
	 */
	public <T> ShopSettingsDialogBuilder component(Setting<T> setting,
												   Function<T, DialogInput> inputFactory,
												   Function<DialogResponseView, T> valueReader) {
		if(!setting.isEnabled()){
			return this;
		}
		
		T currentValue = shop.getSetting(setting);
		
		if(currentValue == null){
			currentValue = setting.getDefaultValue();
		}
		
		inputs.add(inputFactory.apply(currentValue));
		
		settings.add(new SettingEntry<>(setting, valueReader));
		
		return this;
	}
	
	/**
	 * Creates and displays the dialog.
	 */
	public void show(Player player) {
		Dialog dialog = Dialog.create(builder -> builder.empty()
														.base(DialogBase.builder(title)
																		.body(List.of(DialogBody.plainMessage(description)))
																		.inputs(inputs)
																		.build())
														.type(DialogType.notice(ActionButton.builder(saveButton)
																							.action(DialogAction.customClick((view, audience) -> {
																								if(!(audience instanceof Player)){
																									return;
																								}
																								
																								save(view);
																							}, ClickCallback.Options.builder().uses(1).build()))
																							.build())));
		
		player.showDialog(dialog);
	}
	
	/**
	 * Reads and saves all registered settings.
	 */
	private void save(DialogResponseView view) {
		for(SettingEntry<?> entry : settings){
			entry.save(shop, view);
		}
		if(shop instanceof AbstractSignShop signSHop){
			signSHop.updateStock();
		}
	}
	
	private record SettingEntry<T>(Setting<T> setting, Function<DialogResponseView, T> reader){
		
		private void save(AbstractShop shop, DialogResponseView view) {
			T value = reader.apply(view);
			
			if(value != null){
				shop.setSetting(setting, value);
			}
		}
	}
}
