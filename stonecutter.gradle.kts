stonecutter active "26.4"

stonecutter parameters {
	replacements {
		string(current.parsed.matches(">26.3")) {
			replace(
				".extractRenderState(graphics, mouseX, mouseY, a)",
				".extractRenderState(graphics)"
			)

			replace(
				"fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {",
				"fun extractContents(graphics: GuiGraphicsExtractor) {"
			)

			replace(
				".extractWidgetRenderState(graphics, mouseX, mouseY, a)",
				".extractWidgetRenderState(graphics)"
			)
			replace(
				"fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float)",
				"fun extractWidgetRenderState(graphics: GuiGraphicsExtractor)"
			)
			replace(
				"fun extractWidgetRenderState(\n\t\tgraphics: GuiGraphicsExtractor,\n\t\tmouseX: Int,\n\t\tmouseY: Int,\n\t\ta: Float\n\t) {",
				"fun extractWidgetRenderState(graphics: GuiGraphicsExtractor) {"
			)

			replace(
				".extractBackground(graphics, mouseX, mouseY, a)",
				".extractBackground(graphics)"
			)
			replace(
				"fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float)",
				"fun extractBackground(graphics: GuiGraphicsExtractor)"
			)

			replace(
				".visible ",
				".isVisible "
			)

			replace(
				"import net.minecraft.client.renderer.RenderPipelines",
				"import net.minecraft.client.gui.GuiPipeline"
			)
			replace(
				"RenderPipelines.GUI_",
				"GuiPipeline."
			)
		}
	}
}
