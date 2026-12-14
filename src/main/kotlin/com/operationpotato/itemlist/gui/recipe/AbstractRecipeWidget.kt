package com.operationpotato.itemlist.gui.recipe

import com.operationpotato.itemlist.Keybinds
import com.operationpotato.itemlist.SkyBlockItemList
import com.operationpotato.itemlist.api.impl.PluginManager
import com.operationpotato.itemlist.favorites.FavoritesManager
import com.operationpotato.itemlist.gui.TooltipWidget
import com.operationpotato.itemlist.utils.ItemClickAction
import com.operationpotato.itemlist.utils.RepoLibUtils.getOutput
import com.operationpotato.itemlist.utils.Utils.topLeftAlignment
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.ImageWidget
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.layouts.FrameLayout
import net.minecraft.client.gui.layouts.LinearLayout
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.util.CommonColors
import tech.thatgravyboat.repolib.api.RepoAPI
import tech.thatgravyboat.repolib.api.idoverlays.Requirement
import tech.thatgravyboat.repolib.api.recipes.Recipe
import tech.thatgravyboat.repolib.api.recipes.ingredient.AttributeIngredient
import tech.thatgravyboat.repolib.api.recipes.ingredient.EnchantmentIngredient
import tech.thatgravyboat.repolib.api.recipes.ingredient.ItemIngredient
import tech.thatgravyboat.repolib.api.recipes.ingredient.PetIngredient
import tech.thatgravyboat.repolib.api.recipes.ingredient.PotionIngredient
import tech.thatgravyboat.repolib.api.recipes.ingredient.RuneIngredient
import tech.thatgravyboat.skyblockapi.helpers.McFont
import tech.thatgravyboat.skyblockapi.utils.text.Text
import tech.thatgravyboat.skyblockapi.utils.text.TextBuilder.append
import tech.thatgravyboat.skyblockapi.utils.text.TextColor
import tech.thatgravyboat.skyblockapi.utils.text.TextStyle.color
import java.util.function.Consumer

abstract class AbstractRecipeWidget(val recipe: Recipe<*>, width: Int, height: Int, val title: String? = null) :
	AbstractWidget(0, 0, width, height, Text.of(title ?: "Recipe Widget")) {

	private val requirementArrowOverlay = SkyBlockItemList.id("recipe/requirement_arrow")
	protected val container = FrameLayout(0, 0, width, height)
	private var dragTarget: AbstractWidget? = null

	// TODO: use RepoLib stuff when that updates
	protected val requirement: List<Requirement>? = if (RepoAPI.isInitialized()) {
		when (val ingredient = recipe.getOutput()) {
			is ItemIngredient -> RepoAPI.overlays().getItem(ingredient.id())
			is PetIngredient -> RepoAPI.overlays().getPet(ingredient.id(), ingredient.tier())
			is EnchantmentIngredient -> RepoAPI.overlays().getEnchantment(ingredient.id(), ingredient.level())
			is RuneIngredient -> RepoAPI.overlays().getRune(ingredient.id(), ingredient.tier())
			is AttributeIngredient -> RepoAPI.overlays().getAttribute(ingredient.id())
			is PotionIngredient -> RepoAPI.overlays().getPotion(ingredient.id(), ingredient.level())
			else -> null
		}?.requirements
	} else {
		null
	}

	fun visitItems(consumer: Consumer<AbstractWidget>) = container.visitWidgets(consumer)

	protected fun addExtra() {
		title?.let {
			container.addChild(
				StringWidget(Text.of(it, CommonColors.DARK_GRAY).apply { withoutShadow() }, McFont.self).apply {
					setMaxWidth(this@AbstractRecipeWidget.width - 10, StringWidget.TextOverflow.SCROLLING)
				},
				container.newChildLayoutSettings()
					.alignHorizontallyCenter()
					.alignVerticallyTop()
					.paddingTop(5)
			)
		}

		val buttons = PluginManager.getRecipeButtons(recipe)
		val verticalButtons = LinearLayout.vertical().spacing(3).apply {
			buttons.forEach { button -> addChild(button) }
		}
		container.addChild(
			verticalButtons,
			container.newChildLayoutSettings().alignVerticallyBottom().alignHorizontallyRight()
				.paddingBottom(5).paddingRight(5)
		)
	}

	protected fun addRequirementsArrow(x: Int, y: Int, arrowWidth: Int = 22, arrowHeight: Int = 15) {
		val requirements = requirement ?: return

		val tooltip = Text.multiline(
			Text.of("Requires: ", TextColor.GRAY),
			requirements.map {
				Text.of(" - ") {
					color = TextColor.DARK_GRAY
					append(it.formattedString(), TextColor.GRAY)
				}
			}
		)

		container.addChild(
			ImageWidget.sprite(arrowWidth, arrowHeight, requirementArrowOverlay),
			container.topLeftAlignment(x, y)
		)
		container.addChild(TooltipWidget(tooltip, arrowWidth, arrowHeight), container.topLeftAlignment(x, y))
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

	// Needed for clicks inside IngredientDisplay
	override fun isValidClickButton(info: MouseButtonInfo): Boolean {
		return info.button() in ItemClickAction.validButtons
	}

	override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
		var handled = false
		dragTarget = null
		container.visitWidgets { widget ->
			if (widget.isHovered) {
				widget.onClick(event, doubleClick)
				handled = true
				dragTarget = widget
			}
		}

		if (!handled) {
			super.onClick(event, doubleClick)
		}
	}

	override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
		val target = dragTarget ?: return super.mouseDragged(event, dragX, dragY)
		return target.mouseDragged(event, dragX, dragY)
	}

	override fun mouseReleased(event: MouseButtonEvent): Boolean {
		val target = dragTarget
		dragTarget = null
		if (target != null && target.mouseReleased(event)) return true
		return super.mouseReleased(event)
	}

	override fun mouseScrolled(x: Double, y: Double, scrollX: Double, scrollY: Double): Boolean {
		var handled = false
		container.visitWidgets { widget ->
			if (widget.isHovered && widget.mouseScrolled(x, y, scrollX, scrollY)) handled = true
		}
		return handled
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		var handled = false
		container.visitWidgets { widget ->
			if (widget.isHovered && widget.keyPressed(event)) handled = true
		}
		if (handled) return true
		if (Keybinds.favoriteItem.matches(event)) {
			if (FavoritesManager.isFavoriteRecipe(recipe)) {
				FavoritesManager.removeFavoriteRecipe(recipe)
			} else {
				FavoritesManager.addFavoriteRecipe(recipe)
			}
			return true
		}
		return false
	}

	override fun updateWidgetNarration(output: NarrationElementOutput) {}
}
