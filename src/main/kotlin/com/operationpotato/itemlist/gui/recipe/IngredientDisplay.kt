package com.operationpotato.itemlist.gui.recipe

import com.operationpotato.itemlist.Keybinds
import com.operationpotato.itemlist.api.impl.PluginManager
import com.operationpotato.itemlist.compat.IconographicCompat
import com.operationpotato.itemlist.utils.ItemClickAction
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McFont
import tech.thatgravyboat.skyblockapi.helpers.McLevel
import tech.thatgravyboat.skyblockapi.helpers.McPlayer
import tech.thatgravyboat.skyblockapi.platform.pushPop
import tech.thatgravyboat.skyblockapi.platform.translate

class IngredientDisplay(
	val stack: ItemStack,
	val showStackSize: Boolean = true,
	private val clickOverride: ((MouseButtonEvent) -> Boolean)? = null,
	private val extraTooltip: List<Component> = emptyList(),
) : AbstractWidget(0, 0, STACK_SIZE, STACK_SIZE, Component.empty()) {

	fun getTooltipLines(): List<Component> {
		val tooltipStyle = if (McClient.options.advancedItemTooltips) {
			TooltipFlag.Default.ADVANCED
		} else {
			TooltipFlag.Default.NORMAL
		}
		return stack.getTooltipLines(Item.TooltipContext.of(McLevel.self), McPlayer.self, tooltipStyle) + extraTooltip
	}

	override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor) {
		if (stack.isEmpty) return

		graphics.pushPop {
			graphics.translate(x, y)
			if (isHovered) graphics.blitSprite(
				GuiPipeline.TEXTURED, HIGHLIGHT_BACK, -4, -4, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE
			)

			graphics.fakeItem(stack, 0, 0)
			if (showStackSize) graphics.itemDecorations(McFont.self, stack, 0, 0)

			if (isHovered) graphics.blitSprite(
				GuiPipeline.TEXTURED, HIGHLIGHT_FRONT, -4, -4, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE
			)
		}

		if (isHovered) {
			IconographicCompat.withItem(stack) {
				graphics.setComponentTooltipForNextFrame(
					McFont.self, getTooltipLines(),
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
		if (clickOverride?.invoke(event) == true) return
		ItemClickAction.handleClick(event, stack)
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (PluginManager.provideHoveredItem(stack, event)) return true
		if (Keybinds.handleKeybind(stack, event)) return true
		return false
	}

	override fun updateWidgetNarration(output: NarrationElementOutput) {}

	companion object {
		const val STACK_SIZE = 16
		const val HIGHLIGHT_SIZE = 24

		private val HIGHLIGHT_BACK: Identifier = Identifier.withDefaultNamespace("container/slot_highlight_back")
		private val HIGHLIGHT_FRONT: Identifier = Identifier.withDefaultNamespace("container/slot_highlight_front")
	}
}
