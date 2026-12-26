package com.operationpotato.itemlist.gui

import com.operationpotato.itemlist.Keybinds
import com.operationpotato.itemlist.api.impl.PluginManager
import com.operationpotato.itemlist.config.ConfigManager
import com.operationpotato.itemlist.utils.ThreadUtils
import com.operationpotato.itemlist.utils.ThreadUtils.cancelAndSubmit
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractContainerWidget
import net.minecraft.client.gui.components.events.GuiEventListener
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.CommonColors
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McFont
import java.util.*
import java.util.concurrent.Future
import kotlin.jvm.optionals.getOrNull
import kotlin.time.Duration.Companion.seconds

abstract class AbstractItemList(width: Int, height: Int) :
	AbstractContainerWidget(
		0, 0, width, height, Component.empty(), defaultSettings(8)
	) {

	val itemListHeight: Int
		get() = height - 2 * PADDING - 2 * McFont.height

	var layout: PaginatedGridLayout = PaginatedGridLayout(0, 0)
	var itemSize: Int = StackDisplay.STACK_SIZE
	var itemCount: Int = 0
	var scrollAmountWidget: TemporalTextWidget? = null

	var visibleCols: Int = 0
	var visibleRows: Int = 0
	var horizontalPadding: Int = 4
	var currentPage: Int = 1
	var maxPages: Int = 1

	var sortingFuture: Future<*>? = null
	var positioningCallback: Runnable? = null
	open var alwaysShowPageText: Boolean = true
	var addedPageTextPadding: Boolean = true

	abstract fun getItems(): List<StackDisplay>
	abstract fun getAllItems(): List<StackDisplay>

	fun updatePositionsAsync() {
		sortingFuture = ThreadUtils.SORTING_EXECUTOR.cancelAndSubmit(sortingFuture, ::updatePositions)
	}

	fun switchPage(page: Int) {
		layout.switchPage(page)
		currentPage = layout.activePage
	}

	fun shouldShowPageText(): Boolean = alwaysShowPageText || maxPages > 1

	// Off-Thread
	fun updatePositions() {
		val previouslyVisibleCols = visibleCols
		val previouslyVisibleRows = visibleRows
		val prevItemCount = itemCount
		val adjustedWidth = width - PADDING

		visibleCols = Math.ceilDiv(adjustedWidth, itemSize)
		horizontalPadding = (adjustedWidth - visibleCols * itemSize) / 2
		visibleRows = Math.ceilDiv(itemListHeight, itemSize)
		itemCount = getItems().size
		if ((PluginManager.didExclusionZonesChange() && layout.compareExcludedAreas()) ||
			visibleCols != previouslyVisibleCols || visibleRows != previouslyVisibleRows ||
			itemCount != prevItemCount || addedPageTextPadding != shouldShowPageText()
		) {
			positionDisplays(visibleCols, visibleRows, itemSize)
			layout.switchPage(currentPage - 1)
			positioningCallback?.run()
		}
	}

	// Off-Thread
	fun positionDisplays(maxCols: Int, maxRows: Int, scaledSize: Int) {
		addedPageTextPadding = shouldShowPageText()
		val itemY = if (!addedPageTextPadding) y + PADDING / 2 else y + PADDING + McFont.height / 2
		val newLayout = PaginatedGridLayout(x + PADDING / 2 + horizontalPadding, itemY)
		newLayout.addChildren(getItems(), maxCols, maxRows, scaledSize)
		layout = newLayout
		maxPages = layout.pages
		currentPage = if (maxPages == 0) 0 else currentPage.coerceIn(1, maxPages)
	}

	private var scaledList: List<StackDisplay>? = null
	private var scaledSize: Int = -1

	fun scaleChildren() {
		val all = getAllItems()
		// Runs on the render thread whenever a screen opens, so skip the pass if nothing changed
		if (all === scaledList && scaledSize == itemSize) return
		all.forEach { it.scale(itemSize) }
		scaledList = all
		scaledSize = itemSize
	}

	override fun contentHeight(): Int {
		return height
	}

	override fun children(): List<GuiEventListener> = layout.getPageWidgets()

	fun scrollPage(scrollDown: Boolean) {
		if (scrollDown) {
			currentPage += 1
			if (currentPage > maxPages) {
				currentPage -= maxPages
			}
		} else {
			currentPage -= 1
			if (currentPage < 1) {
				currentPage += maxPages
			}
		}
		currentPage = if (maxPages == 0) 0
		else currentPage.coerceIn(1, maxPages)
		layout.switchPage(currentPage - 1)
	}

	private val minScale = 0.5f
	private val maxScale = 3f
	fun scrollItemSize(scrollY: Double) {
		val previousSize = itemSize
		itemSize += if (scrollY > 0) 1 else -1
		itemSize = itemSize.coerceIn(
			(minScale * StackDisplay.STACK_SIZE).toInt(),
			(maxScale * StackDisplay.STACK_SIZE).toInt()
		)
		scrollAmountWidget = TemporalTextWidget(
			x + width / 2, itemListHeight / 2, 0.75.seconds,
			Component.literal("${(itemSize / StackDisplay.STACK_SIZE.toFloat() * 100).toInt()}%"), McFont.self
		)
		// ignore resize if size unchanged, i.e. at limits.
		if (itemSize == previousSize) return
		scaleChildren()
		updatePositionsAsync()
	}

	override fun mouseScrolled(
		x: Double,
		y: Double,
		scrollX: Double,
		scrollY: Double
	): Boolean {
		if (!visible) return false
		if (!super.isMouseOver(x, y)) return false
		if (PluginManager.isInAnyExclusionZone(x, y)) return false
		if (McClient.self.hasControlDown()) {
			scrollItemSize(scrollY)
		} else if (ConfigManager.get().general.scrollToNavigate){
			scrollPage(scrollY < 0)
		}
		return true
	}

	override fun isMouseOver(mouseX: Double, mouseY: Double): Boolean {
		if (!super.isMouseOver(mouseX, mouseY)) return false
		return getChildAt(mouseX, mouseY).isPresent
	}

	override fun getChildAt(mouseX: Double, mouseY: Double): Optional<GuiEventListener> {
		val widgets = layout.getPageWidgets()
		val expanded = widgets.find { it is CollapsibleStackDisplay && it.isExpanded && it.isMouseOver(mouseX, mouseY) }
		if (expanded != null) return Optional.of(expanded)
		return super.getChildAt(mouseX, mouseY)
	}

	override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor) {
		if (PluginManager.didExclusionZonesChange()) updatePositionsAsync()
		if (shouldShowPageText()) graphics.centeredText(
			McFont.self, Component.literal("${currentPage}/${maxPages}"),
			x + width / 2, y + McFont.height, CommonColors.WHITE
		)
		graphics.enableScissor(x, y, x + width - horizontalPadding, y + height)
		//? if >26.3 {
		val mouseX = graphics.mouseX()
		val mouseY = graphics.mouseY()
		//? }

		var expandedWidget: CollapsibleStackDisplay? = null
		layout.visitPageWidgets {
			if (expandedWidget != null) return@visitPageWidgets
			if (it is CollapsibleStackDisplay && it.isMouseOver(mouseX.toDouble(), mouseY.toDouble())) {
				expandedWidget = it
			}
		}


		layout.visitPageWidgets {
			if (it !== expandedWidget) {
				if (it is CollapsibleStackDisplay) it.resetState()
				//? if >26.3 {
				if (expandedWidget != null) {
					graphics.extractWithoutMouse {
						it.extractRenderState(graphics)
					}
				} else {
					it.extractRenderState(graphics)
				}
				//? } else {
				/*// Needs to be -1,-1 when rendering collapsed stuff so the items below don't render their tooltip
				val renderMouseX = if (expandedWidget != null) -1 else mouseX
				val renderMouseY = if (expandedWidget != null) -1 else mouseY
				it.extractRenderState(graphics, renderMouseX, renderMouseY, a)
				*///? }
			}
		}

		expandedWidget?.extractRenderState(graphics)

		scrollAmountWidget?.extractRenderState(graphics)
		if (scrollAmountWidget?.expired() == true) scrollAmountWidget = null
		graphics.disableScissor()
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (!isActive) return false
		val mousePos = McClient.mouse
		val child = getChildAt(mousePos.first, mousePos.second).getOrNull()
		if (child !is StackDisplay) return false
		if (PluginManager.provideHoveredItem(child.hoveredStack, event)) return true
		return Keybinds.handleKeybind(child.hoveredStack, event)
	}

	override fun updateWidgetNarration(output: NarrationElementOutput) {}

	companion object {
		const val PADDING = StackDisplay.STACK_SIZE
	}
}
