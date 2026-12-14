package com.operationpotato.itemlist.gui.recipe

import com.operationpotato.itemlist.SkyBlockItemList
import com.operationpotato.itemlist.gui.AbstractPagedListScreen
import com.operationpotato.itemlist.utils.ItemClickAction
import com.operationpotato.itemlist.utils.RepoLibUtils.toItemStack
import com.operationpotato.itemlist.utils.Utils.topLeftAlignment
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ImageWidget
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.layouts.FrameLayout
import net.minecraft.client.gui.layouts.GridLayout
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.util.CommonColors
import tech.thatgravyboat.repolib.api.mobs.Mob
import tech.thatgravyboat.skyblockapi.helpers.McFont
import tech.thatgravyboat.skyblockapi.helpers.McScreen
import tech.thatgravyboat.skyblockapi.utils.text.Text
import kotlin.math.max

class MobDropWidget(val mob: Mob, width: Int = 176) :
	AbstractWidget(0, 0, width, calculateHeight(mob), Text.of("Dropped By")) {

	private val container = FrameLayout(0, 0, width, height)

	init {
		container.addChild(ImageWidget.sprite(width, height, SkyBlockItemList.id("recipe/items")))

		container.addChild(
			StringWidget(Text.of(mob.name, CommonColors.DARK_GRAY).apply { withoutShadow() }, McFont.self).apply {
				setMaxWidth(this@MobDropWidget.width - 10, StringWidget.TextOverflow.SCROLLING)
			},
			container.newChildLayoutSettings()
				.alignHorizontallyCenter()
				.alignVerticallyTop()
				.paddingTop(5)
		)

		val grid = GridLayout().apply { spacing(2) }
		@Suppress("CAN_BE_VAL") var index = 0

		val allDrops = mob.lootTables.flatMap { it.drops }
		allDrops.forEach { drop ->
			val stack = drop.toItemStack()
			if (!stack.isEmpty) {
				grid.addChild(IngredientDisplay(stack), index / 7, index % 7)
				index++
			}
		}

		container.addChild(grid, container.topLeftAlignment(26, 17))

		if (mob.lootTables.size > 1) {
			val linkButton = Button.builder(Text.of("M")) { _ ->
				AbstractPagedListScreen.handleMob(mob, McScreen.self)
			}.apply {
				size(12, 12)
				tooltip(Tooltip.create(Text.of("Open Mob Drops Screen")))
			}.build()

			container.addChild(
				linkButton,
				container.newChildLayoutSettings().alignVerticallyBottom().alignHorizontallyRight()
					.paddingBottom(5).paddingRight(5)
			)
		}

		container.arrangeElements()
	}

	override fun setX(x: Int) {
		super.setX(x)
		container.x = x
		container.arrangeElements()
	}

	override fun setY(y: Int) {
		super.setY(y)
		container.y = y
		container.arrangeElements()
	}

	override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor) {
		container.visitWidgets { widget ->
			widget.extractRenderState(graphics)
		}
	}

	override fun isValidClickButton(info: MouseButtonInfo): Boolean {
		return info.button() in ItemClickAction.validButtons
	}

	override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
		var handled = false
		container.visitWidgets { widget ->
			if (widget.isHovered) {
				widget.onClick(event, doubleClick)
				handled = true
			}
		}
		if (!handled) {
			super.onClick(event, doubleClick)
		}
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		var handled = false
		container.visitWidgets { widget ->
			if (widget.isHovered && widget.keyPressed(event)) {
				handled = true
			}
		}
		return handled
	}

	override fun updateWidgetNarration(output: NarrationElementOutput) {}

	companion object {
		private fun calculateHeight(mob: Mob): Int {
			val validDropsCount = mob.lootTables.flatMap { it.drops }.count { !it.toItemStack().isEmpty }
			val rows = max(1, (validDropsCount + 6) / 7)
			return 32 + (rows * 18)
		}
	}
}
