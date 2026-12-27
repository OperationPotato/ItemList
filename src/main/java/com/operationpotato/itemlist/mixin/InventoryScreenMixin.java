package com.operationpotato.itemlist.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.operationpotato.itemlist.SkyBlockItemList;
import com.operationpotato.itemlist.gui.ItemPanel;
import com.operationpotato.itemlist.gui.favorites.FavoritesPanel;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {
	@WrapWithCondition(
		//~ if >= 26.4 ';IIF)' -> ';)'
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
		at = @At(
			value = "INVOKE",
			//~ if >= 26.4 ';II)' -> ';)'
			target = "Lnet/minecraft/client/gui/screens/inventory/EffectsInInventory;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"
		)
	)
	//~ if >= 26.4 'graphics, int mouseX, int mouseY)' -> 'graphics)'
	private boolean skyblockItemList$extractRenderState(EffectsInInventory statusEffectsDisplay, GuiGraphicsExtractor graphics) {
		return !SkyBlockItemList.INSTANCE.hideEffects();
	}

	@WrapMethod(method = "showsActiveEffects")
	private boolean skyblockItemList$showsActiveEffects(Operation<Boolean> original) {
		return !SkyBlockItemList.INSTANCE.hideEffects() && original.call();
	}

	@Inject(method = "onRecipeBookButtonClick", at = @At("HEAD"))
	public void skyblockItemList$onButtonClick(CallbackInfo ci) {
		ItemPanel itemPanel = SkyBlockItemList.INSTANCE.getInstance();
		if (itemPanel != null) itemPanel.updateWidth();
		FavoritesPanel favoritesPanel = SkyBlockItemList.INSTANCE.getFavoriteInstance();
		if (favoritesPanel != null) favoritesPanel.updateWidth();
	}
}
