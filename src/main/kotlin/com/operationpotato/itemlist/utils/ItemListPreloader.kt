package com.operationpotato.itemlist.utils

import com.operationpotato.itemlist.SkyBlockItemList
import com.operationpotato.itemlist.gui.EntireListWidget
import com.operationpotato.itemlist.utils.ThreadUtils.cancelAndSubmit
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import tech.thatgravyboat.repolib.api.RepoAPI
import tech.thatgravyboat.repolib.api.RepoStatus
import tech.thatgravyboat.skyblockapi.api.SkyBlockAPI
import tech.thatgravyboat.skyblockapi.api.events.location.SkyBlockLocationEvent
import tech.thatgravyboat.skyblockapi.api.events.repo.RepoEvent
import tech.thatgravyboat.skyblockapi.helpers.McLevel
import java.util.concurrent.Future

/**
 * Keeps the cached item list in sync with the registries and the SkyBlock repo.
 */
object ItemListPreloader {
	private var future: Future<*>? = null

	fun init() {
		// Registries are replaced on reconnect, so everything built from them must be dropped.
		ClientConfigurationConnectionEvents.COMPLETE.register { _, _ -> ReloadableLazy.invalidateAll() }

		ClientPlayConnectionEvents.JOIN.register { _, _, _ -> preload() }
		SkyBlockAPI.eventBus.register<SkyBlockLocationEvent.Join> { preload() }
		SkyBlockAPI.eventBus.register<RepoEvent.Reload> {
			if (it.status != RepoStatus.SUCCESS) return@register
			ReloadableLazy.invalidateAll()
			preload()
		}
	}

	fun preload() {
		if (!RepoAPI.isInitialized()) return
		// Components aren't bound until a world is loaded
		if (!McLevel.hasLevel) return
		if (!SkyBlockItemList.isEnabled()) return
		future = ThreadUtils.SORTING_EXECUTOR.cancelAndSubmit(future) {
			try {
				val start = System.nanoTime()
				val children = EntireListWidget.children
				// Create the stacks too so the first search doesn't have to
				children.forEach { it.warmUp() }
				SkyBlockItemList.logger.info(
					"Preloaded {} item list entries in {} ms",
					children.size, (System.nanoTime() - start) / 1_000_000,
				)
			} catch (e: Exception) {
				SkyBlockItemList.logger.warn("Failed to preload item list", e)
			}
		}
	}
}
