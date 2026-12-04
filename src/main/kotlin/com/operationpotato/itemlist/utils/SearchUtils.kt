package com.operationpotato.itemlist.utils

import com.operationpotato.itemlist.config.ConfigManager
import com.operationpotato.itemlist.utils.search.AndSearch
import com.operationpotato.itemlist.utils.search.IdentifierSearch
import com.operationpotato.itemlist.utils.search.Search
import com.operationpotato.itemlist.utils.search.TextSearch
import net.minecraft.network.chat.Style
import net.minecraft.util.CommonColors
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.item.ItemStack
import tech.thatgravyboat.skyblockapi.utils.extentions.cleanName
import tech.thatgravyboat.skyblockapi.utils.extentions.getRawLore
import tech.thatgravyboat.skyblockapi.utils.extentions.getSkyBlockId

// TODO: Better search filtering
object SearchUtils {
	fun transformSearch(
		raw: String,
		fuzzy: Boolean = ConfigManager.get().mainList.fuzzySearch,
		allowAllWords: Boolean = true,
	): List<Search> {
		return raw.split("|").map {
			val part = it.trim()
			if (part.startsWith("#")) IdentifierSearch(part.substring(1))
			else it.split("&").map { text ->
				TextSearch(text.trim(), fuzzy, allowAllWords)
			}.let { res ->
				if (res.size == 1) res.first() else AndSearch(res)
			}
		}
	}

	fun isDistinctSearch(a: String, b: String): Boolean {
		if (ConfigManager.get().mainList.fuzzySearch) return true
		val aFilter = transformSearch(a)
		val bFilter = transformSearch(b)
		if (bFilter.size != aFilter.size) return true
		aFilter.forEachIndexed { index, aSearch ->
			val bSearch = bFilter[index]
			if (!aSearch.contains(bSearch)) return true
		}
		return false
	}

	fun highlightSearch(text: String, offset: Int): FormattedCharSequence {
		return { visitor ->
			var color: Int? = null // persists until the next space
			for (i in text.indices) {
				val codePoint = text.codePointAt(i)
				var style = Style.EMPTY // for this codepoint only
				when (codePoint) {
					'@'.code -> if (i == 0) color = CommonColors.COSMOS_PINK
					' '.code -> color = null
					'|'.code, '&'.code -> style = style.withColor(CommonColors.SOFT_YELLOW)
					'#'.code -> color = CommonColors.GREEN
				}
				if (color != null) {
					style = style.withColor(color)
				}
				visitor.accept(i, style, codePoint)
			}
			true
		}
	}

	private fun evaluateSearch(search: Search, stackName: String, combinedLore: String, skyblockId: String?): Boolean =
		when (search) {
			is IdentifierSearch -> if (skyblockId == null) false else search.matches(skyblockId)
			is TextSearch -> search.matches(stackName) || search.matches(combinedLore) ||
				search.matchesAllWords("$stackName $combinedLore")
			is AndSearch -> search.conditions.all { evaluateSearch(it, stackName, combinedLore, skyblockId) }
			else -> false
		}

	fun matches(stackName: String, loreLines: List<String>, skyblockId: String?, searches: List<Search>): Boolean {
		val combinedLore = loreLines.joinToString(" ")
		return searches.any {
			return@any evaluateSearch(it, stackName, combinedLore, skyblockId)
		}
	}

	fun matchesSearch(stack: ItemStack, searches: List<Search>): Boolean {
		if (stack.isEmpty) return false
		val stackName = stack.cleanName.lowercase()
		val loreLines = stack.getRawLore().map { it.lowercase() }
		val skyblockId = stack.getSkyBlockId()
		return matches(stackName, loreLines, skyblockId, searches)
	}
}
