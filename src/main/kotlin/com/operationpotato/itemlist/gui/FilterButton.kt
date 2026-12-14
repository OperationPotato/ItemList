package com.operationpotato.itemlist.gui

import com.mojang.blaze3d.platform.InputConstants
import com.operationpotato.itemlist.SkyBlockItemList
import com.operationpotato.itemlist.utils.ComponentUtils
import com.operationpotato.itemlist.utils.SkyBlockItemCategory
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
//? if >26.3
import net.minecraft.client.gui.components.AbstractCycleButton
import net.minecraft.client.gui.components.CycleButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.CommonColors
import java.util.function.Consumer

class FilterButton(default: SkyBlockItemCategory, val consumer: Consumer<SkyBlockItemCategory>) :
	CycleButton<SkyBlockItemCategory>(
		0, 0, 16, 16,
		//? if <26.4
		//Component.empty(),
		Component.literal("Filter"),
		0,
		default,
		{ default },
		ValueSupplier(),
		SkyBlockItemCategory::asComponent,
		{ btn -> btn.value.asComponent() },
		::onValueChanged,
		::createFilterTooltip,
		DisplayState.VALUE,
		{ _, _ -> null },
	) {

	var color: Int = CommonColors.WHITE

	override fun shouldTakeFocusAfterInteraction(): Boolean = false

	override fun extractContents(graphics: GuiGraphicsExtractor) {
		graphics.blitSprite(
			GuiPipeline.TEXTURED,
			FILTER,
			x,
			y,
			width,
			height,
			color
		)
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		if (!isActive || !isMouseOver(event.x, event.y)) return false
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) onClick(event, doubleClick)
		else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			value = when (value) {
				SkyBlockItemCategory.ALL -> SkyBlockItemCategory.CUSTOM
				SkyBlockItemCategory.CUSTOM -> SkyBlockItemCategory.ALL
				else -> SkyBlockItemCategory.ALL
			}
			//? if >26.3 {
			index = value.ordinal
			updateValue(value)
			//? }
			onValueChanged(this, value)
		}
		this.playDownSound(Minecraft.getInstance().soundManager)
		return true
	}

	override fun setValue(newValue: SkyBlockItemCategory) {
		super.setValue(newValue)
		updateColor(this, this.value)
	}

	companion object {
		val FILTER: Identifier = SkyBlockItemList.id("filter")

		//~ if >26.3 'CycleButton<' -> 'AbstractCycleButton<'
		fun onValueChanged(btn: AbstractCycleButton<SkyBlockItemCategory>, category: SkyBlockItemCategory) {
			if (btn !is FilterButton) return
			updateColor(btn, category)
			btn.consumer.accept(category)
		}

		fun updateColor(btn: FilterButton, category: SkyBlockItemCategory) {
			btn.color = when (category) {
				SkyBlockItemCategory.ALL -> CommonColors.WHITE
				SkyBlockItemCategory.CUSTOM -> CommonColors.SOFT_YELLOW
				else -> CommonColors.GREEN
			}
		}

		fun createFilterTooltip(category: SkyBlockItemCategory): Tooltip {
			val options = ComponentUtils.getCycleEnumOptions(category)
			var line = Component.empty().append(category.asComponent().withStyle(ChatFormatting.GREEN))
			line = line.append(ComponentUtils.joinComponents(options))
			return Tooltip.create(line, null)
		}
	}

	class ValueSupplier : ValueListSupplier<SkyBlockItemCategory> {
		override fun getSelectedList(): List<SkyBlockItemCategory> = SkyBlockItemCategory.entries
		override fun getDefaultList(): List<SkyBlockItemCategory> = SkyBlockItemCategory.entries
	}
}
