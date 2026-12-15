package com.operationpotato.itemlist.gui

import com.operationpotato.itemlist.compat.IconographicCompat
import com.operationpotato.itemlist.config.ConfigManager
import com.operationpotato.itemlist.utils.ItemClickAction
import com.operationpotato.itemlist.utils.ScaledItemRenderer
import com.operationpotato.itemlist.utils.SearchUtils
import com.operationpotato.itemlist.utils.SkyBlockItemCategory
import com.operationpotato.itemlist.utils.search.Search
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import tech.thatgravyboat.skyblockapi.api.repo.LazyItemStack
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McFont
import tech.thatgravyboat.skyblockapi.helpers.McLevel
import tech.thatgravyboat.skyblockapi.helpers.McPlayer
import tech.thatgravyboat.skyblockapi.platform.pushPop
import tech.thatgravyboat.skyblockapi.platform.scale
import tech.thatgravyboat.skyblockapi.platform.translate
import tech.thatgravyboat.skyblockapi.utils.extentions.cleanName
import tech.thatgravyboat.skyblockapi.utils.extentions.getRawLore
import tech.thatgravyboat.skyblockapi.utils.extentions.getSkyBlockId

open class StackDisplay(
	val lazyStack: LazyItemStack,
	val type: SkyBlockItemCategory,
	val isVanilla: Boolean = false
) : AbstractWidget(0, 0, STACK_SIZE, STACK_SIZE, Component.empty()) {

	var stack: ItemStack = ItemStack.EMPTY
	var scale: Float = 1f

	val stackName: String by lazy { stack.cleanName.lowercase() }
	val loreLines: List<String> by lazy { stack.getRawLore().map { it.lowercase() } }
	val itemId: String? by lazy { stack.getSkyBlockId() }

	open val hoveredStack: ItemStack get() = stack

	// Off-Thread
	open fun warmUp() {
		createStackIfEmpty()
		stackName
		loreLines
		itemId
	}

	protected fun createStackIfEmpty() {
		if (stack.isEmpty) stack = lazyStack.create()
	}

	open fun getTooltipLines(stack: ItemStack): List<Component> {
		val tooltipStyle = if (McClient.options.advancedItemTooltips) {
			TooltipFlag.Default.ADVANCED
		} else {
			TooltipFlag.Default.NORMAL
		}
		return stack.getTooltipLines(Item.TooltipContext.of(McLevel.self), McPlayer.self, tooltipStyle)
	}

	fun extractStack(graphics: GuiGraphicsExtractor, stack: ItemStack, x: Int, y: Int, isHovered: Boolean) {
		graphics.pushPop {
			graphics.translate(x, y)
			graphics.scale(scale, scale)
			if (isHovered) graphics.blitSprite(
				GuiPipeline.TEXTURED, HIGHLIGHT_BACK, -4, -4, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE
			)
			if (scale > 1f && ConfigManager.get().general.nonPixelatedItemScale) {
				ScaledItemRenderer.extract(graphics, stack, 0, 0)
			} else {
				graphics.fakeItem(stack, 0, 0)
			}
			if (isHovered) graphics.blitSprite(
				GuiPipeline.TEXTURED, HIGHLIGHT_FRONT, -4, -4, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE
			)
		}
	}

	override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor) {
		createStackIfEmpty()
		extractStack(graphics, stack, x, y, isHovered)
		if (isHovered) {
			IconographicCompat.withItem(stack) {
				graphics.setComponentTooltipForNextFrame(
					McFont.self, getTooltipLines(stack),
					//~ if >26.3 'mouse' -> 'graphics.mouse', ',' -> '(),'
					graphics.mouseX(), graphics.mouseY(),
					stack.get(DataComponents.TOOLTIP_STYLE)
				)
			}
		}
	}

	override fun isValidClickButton(info: MouseButtonInfo): Boolean {
		return info.button() in ItemClickAction.validButtons
	}

	override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
		ItemClickAction.handleClick(event, stack)
	}

	fun scale(scaledSize: Int) {
		setSize(scaledSize, scaledSize)
		this.scale = scaledSize / STACK_SIZE.toFloat()
	}

	open fun matchesSearch(searches: List<Search>): Boolean {
		createStackIfEmpty()
		return SearchUtils.matches(stackName, loreLines, itemId, searches)
	}

	override fun updateWidgetNarration(output: NarrationElementOutput) {}

	companion object {
		const val STACK_SIZE = 16
		const val HIGHLIGHT_SIZE = 24

		val HIGHLIGHT_BACK: Identifier = Identifier.withDefaultNamespace("container/slot_highlight_back")
		val HIGHLIGHT_FRONT: Identifier = Identifier.withDefaultNamespace("container/slot_highlight_front")
	}
}
