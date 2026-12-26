package com.operationpotato.itemlist.api.impl

import com.operationpotato.itemlist.api.Plugin
import com.operationpotato.itemlist.api.supportedscreen.ScreenBounds
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.world.item.ItemStack
import org.jetbrains.annotations.ApiStatus
import tech.thatgravyboat.repolib.api.recipes.Recipe
import tech.thatgravyboat.skyblockapi.helpers.McScreen

@ApiStatus.Internal
object PluginManager {
	private val plugins: List<Plugin> =
		FabricLoader.getInstance().getEntrypoints("skyblock-item-list", Plugin::class.java)
			.sortedByDescending { it is DefaultPlugin } // load DefaultPlugin first
	private val exclusionZoneManager = ExclusionZoneManagerImpl()
	private val excludedScreensManager = ExcludedScreensManagerImpl()
	private val hoveredItemManager = HoveredItemManagerImpl()
	private val recipeButtonsManager = RecipeButtonsManagerImpl()
	private val supportedScreenManager = SupportedScreenManagerImpl()

	init {
		registerPlugins()
	}

	fun registerPlugins() {
		for (plugin in plugins) {
			plugin.registerExclusionZones(exclusionZoneManager)
			plugin.registerExcludedScreens(excludedScreensManager)
			plugin.registerHoveredItems(hoveredItemManager)
			plugin.registerRecipeButtons(recipeButtonsManager)
			plugin.registerSupportedScreens(supportedScreenManager)
		}
	}

	fun onScreenOpened(screen: Screen): String? {
		val res = excludedScreensManager.checkScreen(screen)
		exclusionZoneManager.onScreenOpened(screen)
		return res
	}

	fun onScreenClosed() {
		exclusionZoneManager.onScreenClosed()
	}

	fun refreshExclusionZones() {
		exclusionZoneManager.calculateExclusionZones()
	}

	fun getExclusionZones(): List<ExclusionZone> {
		return exclusionZoneManager.getExclusionZones()
	}

	fun isInAnyExclusionZone(x: Double, y: Double): Boolean {
		for ((rect) in getExclusionZones()) {
			if (x >= rect.x && x < rect.x + rect.width && y >= rect.y && y < rect.y + rect.height) {
				return true
			}
		}
		return false
	}

	fun didExclusionZonesChange(): Boolean {
		return exclusionZoneManager.getHasChanged()
	}

	fun provideHoveredItem(stack: ItemStack, keyEvent: KeyEvent): Boolean {
		return hoveredItemManager.provideHoveredItem(McScreen.self!!, stack, keyEvent)
	}

	fun getHoveredItem(screen: Screen): ItemStack? {
		return hoveredItemManager.getHoveredItem(screen)
	}

	fun getRecipeButtons(recipe: Recipe<*>): List<AbstractWidget> {
		return recipeButtonsManager.getButtons(recipe)
	}

	fun getScreenBounds(screen: Screen, width: Int, height: Int): ScreenBounds? {
		return supportedScreenManager.getBounds(screen, width, height)
	}
}
