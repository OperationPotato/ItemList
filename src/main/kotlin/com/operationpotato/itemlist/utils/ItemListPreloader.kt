package com.operationpotato.itemlist.utils

import com.operationpotato.itemlist.SkyBlockItemList
import com.operationpotato.itemlist.gui.EntireListWidget
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import tech.thatgravyboat.repolib.api.RepoAPI
import tech.thatgravyboat.repolib.api.RepoStatus
import tech.thatgravyboat.skyblockapi.api.SkyBlockAPI
import tech.thatgravyboat.skyblockapi.api.events.location.SkyBlockLocationEvent
import tech.thatgravyboat.skyblockapi.api.events.repo.RepoEvent
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McLevel
import java.util.concurrent.Future

/**
 * Keeps the cached item list in sync with the registries and the SkyBlock repo.
 */
object ItemListPreloader {
	private var future: Future<*>? = null
	private var started = false

	fun init() {
		// Registries are replaced on reconnect, so everything built from them must be dropped.
		ClientConfigurationConnectionEvents.COMPLETE.register { _, _ -> invalidate() }

		ClientPlayConnectionEvents.JOIN.register { _, _, _ -> preload() }
		SkyBlockAPI.eventBus.register<SkyBlockLocationEvent.Join> { preload() }
		SkyBlockAPI.eventBus.register<RepoEvent.Reload> {
			if (it.status != RepoStatus.SUCCESS) return@register
			invalidate()
			preload()
		}
	}

	// Repo events may be posted off-thread
	private fun invalidate() = McClient.runOrNextTick {
		future?.cancel(true)
		future = null
		started = false
		ReloadableLazy.invalidateAll()
	}

	fun preload() = McClient.runOrNextTick {
		if (started) return@runOrNextTick
		if (!RepoAPI.isInitialized()) return@runOrNextTick
		// Components aren't bound until a world is loaded
		if (!McLevel.hasLevel) return@runOrNextTick
		if (!SkyBlockItemList.isEnabled()) return@runOrNextTick
		started = true
		future = ThreadUtils.SORTING_EXECUTOR.submit(::warmUp)
	}

	// Off-Thread
	private fun warmUp() {
		try {
			val start = System.nanoTime()
			val children = EntireListWidget.children
			// Create the stacks too so the first search doesn't have to
			children.forEach {
				if (Thread.currentThread().isInterrupted) return
				it.warmUp()
			}
			SkyBlockItemList.logger.info(
				"Preloaded {} item list entries in {} ms",
				children.size, (System.nanoTime() - start) / 1_000_000,
			)
		} catch (e: Exception) {
			SkyBlockItemList.logger.warn("Failed to preload item list", e)
		}
	}
}
