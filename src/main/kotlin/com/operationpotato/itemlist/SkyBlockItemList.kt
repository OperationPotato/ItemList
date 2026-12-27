package com.operationpotato.itemlist

import com.mojang.logging.LogUtils
import com.operationpotato.itemlist.api.impl.PluginManager
import com.operationpotato.itemlist.config.ConfigManager
import com.operationpotato.itemlist.favorites.FavoritesManager
import com.operationpotato.itemlist.gui.ExclusionZoneDebugWidget
import com.operationpotato.itemlist.gui.ItemPanel
import com.operationpotato.itemlist.gui.favorites.FavoritesPanel
import com.operationpotato.itemlist.utils.ItemListPreloader
import com.operationpotato.itemlist.utils.ItemListSide
import com.operationpotato.itemlist.utils.ScaledItemRenderer
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.fabricmc.fabric.api.event.Event
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.resources.Identifier
import org.slf4j.Logger
import tech.thatgravyboat.skyblockapi.api.location.LocationAPI
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.utils.text.Text
import tech.thatgravyboat.skyblockapi.utils.text.Text.send
import tech.thatgravyboat.skyblockapi.utils.text.TextColor

object SkyBlockItemList : ClientModInitializer {
	val latePhase = id("late")
	val logger: Logger = LogUtils.getLogger()
	var instance: ItemPanel? = null
	var favoriteInstance: FavoritesPanel? = null
	var enableExclusionZoneDebug: Boolean = false

	override fun onInitializeClient() {
		ConfigManager.load()
		FavoritesManager.load()
		Keybinds.init()
		ItemListPreloader.init()
		ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, latePhase)
		ScreenEvents.AFTER_INIT.register(latePhase, ::addItemListWidget)
		ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> resetWidget() }
		ClientLifecycleEvents.CLIENT_STARTED.register { _ ->
			if (ConfigManager.get().mainList.clearSearchOnRestart) ConfigManager.get().mainList.lastSearch = ""
		}
		ClientLifecycleEvents.CLIENT_STOPPING.register {
			ConfigManager.save()
			FavoritesManager.save()
		}
		if (McClient.isDev) ClientCommandRegistrationCallback.EVENT.register(DebugCommands::register)

		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS) {
			if (hideEffects()) {
				//~ if >= 26.4 '_, _' -> '_'
				return@replaceElement HudElement { _ -> }
			}
			return@replaceElement it
		}

		PictureInPictureRendererRegistry.register { ScaledItemRenderer() }
	}

	fun addItemListWidget(mc: Minecraft, screen: Screen, w: Int, h: Int) {
		if (!isEnabled()) return

		val bounds = PluginManager.getScreenBounds(screen, w, h)

		if (bounds != null) {
			val isRightSide = ConfigManager.get().general.listSide == ItemListSide.RIGHT

			val itemAvailableWidth = if (isRightSide) w - bounds.right else bounds.left
			val panelWidth = (itemAvailableWidth * ConfigManager.get().general.maxWidth).toInt()
			val tooSmall = panelWidth < 80

			val itemPanel = instance ?: ItemPanel(0, 0, 0, 0)
			instance = itemPanel

			if (isRightSide) {
				itemPanel.setPosition(w - panelWidth, 0)
			} else {
				itemPanel.setPosition(0, 0)
			}
			itemPanel.setSize(panelWidth - 2, h)
			itemPanel.updatePosition()
			itemPanel.isVisible = ConfigManager.get().general.enabled
			itemPanel.added()
			if (tooSmall) itemPanel.isVisible = false

			Screens.getWidgets(screen).add(itemPanel)

			val favPanel = favoriteInstance ?: FavoritesPanel(0, 0, 0, 0)
			favoriteInstance = favPanel

			val favAvailableWidth = if (isRightSide) bounds.left else w - bounds.right
			val favPanelWidth = (favAvailableWidth * ConfigManager.get().general.maxWidth).toInt()

			if (isRightSide) {
				favPanel.setPosition(0, 0)
			} else {
				favPanel.setPosition(w - favPanelWidth, 0)
			}
			favPanel.setSize(favPanelWidth - 2, h)
			favPanel.updatePosition()
			favPanel.isVisible = ConfigManager.get().general.enabled && ConfigManager.get().favoritesList.enableFavorites
			if (favPanelWidth < 80) favPanel.isVisible = false

			Screens.getWidgets(screen).add(favPanel)

			var modName: String? = PluginManager.onScreenOpened(screen)
			if (modName != null) {
				itemPanel.isVisible = false
				favPanel.isVisible = false
			}

			val mouseScroll = ScreenMouseEvents.allowMouseScroll(screen)
			mouseScroll.addPhaseOrdering(Event.DEFAULT_PHASE, latePhase)
			mouseScroll.register(latePhase) { _, x, y, scrollX, scrollY ->
				if (favPanel.mouseScrolled(x, y, scrollX, scrollY)) false
				else !itemPanel.mouseScrolled(x, y, scrollX, scrollY)
			}
			ScreenMouseEvents.allowMouseClick(screen).register { _, _ ->
				itemPanel.focused = null
				favPanel.focused = null
				true
			}
			val keyPress = ScreenKeyboardEvents.allowKeyPress(screen)
			keyPress.addPhaseOrdering(Event.DEFAULT_PHASE, latePhase)
			keyPress.register(latePhase) { screen, event ->
				if (Keybinds.hideOverlay.matches(event)) {
					if (modName != null) {
						Text.of("Item list was previously hidden by $modName.").withColor(TextColor.YELLOW).send()
						modName = null
					}
					itemPanel.isVisible = !itemPanel.isVisible
					favPanel.isVisible = itemPanel.isVisible && ConfigManager.get().favoritesList.enableFavorites
					ConfigManager.get().general.enabled = itemPanel.isVisible
					return@register false
				}
				if (!favPanel.onScreenKeyPress(screen, event)) return@register false
				if (!itemPanel.onScreenKeyPress(screen, event)) return@register false
				return@register !handleScreenRecipeLookup(screen, event)
			}
			val beforeExtract = ScreenEvents.beforeExtract(screen)
			beforeExtract.addPhaseOrdering(Event.DEFAULT_PHASE, latePhase)
			//~ if >26.3 '{ _, _, _, _, _ ->' -> '{ _, _ ->'
			beforeExtract.register(latePhase) { _, _ ->
				if (!itemPanel.isVisible) return@register
				PluginManager.refreshExclusionZones()
			}

			ScreenEvents.remove(screen).register {
				PluginManager.onScreenClosed()
				if (modName == null && !tooSmall) ConfigManager.get().general.enabled = itemPanel.isVisible
				favPanel.focused = null
				favPanel.removed()
				itemPanel.focused = null
				itemPanel.removed()
			}

			if (screen is CreativeModeInventoryScreen) {
				ScreenKeyboardEvents.allowCharType(screen).register { _, event ->
					!itemPanel.charTyped(event)
				}
			}

			if (enableExclusionZoneDebug) {
				Screens.getWidgets(screen).add(ExclusionZoneDebugWidget())
			}
		}
	}

	fun handleScreenRecipeLookup(screen: Screen, event: KeyEvent): Boolean {
		val item = PluginManager.getHoveredItem(screen) ?: return false
		return Keybinds.handleKeybind(item, event)
	}

	fun resetWidget() {
		instance = null
		favoriteInstance = null
	}

	fun isEnabled() = LocationAPI.isOnSkyBlock || McClient.isDev || ConfigManager.get().general.showOutsideSkyBlock
	fun hideEffects() = isEnabled() && (instance?.isVisible ?: false) && ConfigManager.get().general.hideEffects

	@JvmStatic
	fun id(path: String): Identifier = Identifier.fromNamespaceAndPath("skyblock-item-list", path)
}
