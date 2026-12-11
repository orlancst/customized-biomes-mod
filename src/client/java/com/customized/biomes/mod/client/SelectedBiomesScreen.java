package com.customized.biomes.mod.client;

import com.customized.biomes.mod.CustomizedBiomesMod;
import com.customized.biomes.mod.SelectedBiomes;
import com.customized.biomes.mod.SelectedBiomesCommand;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Lista informativa de los biomas del mundo, abierta desde el menú de pausa. */
public class SelectedBiomesScreen extends Screen {
	public static final Component TITLE = Component.translatable("menu." + CustomizedBiomesMod.MOD_ID + ".selected_biomes");

	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
	private final Screen parent;
	private final List<SelectedBiomes.Dimension> dimensions;
	private BiomeList list;

	public SelectedBiomesScreen(Screen parent, List<SelectedBiomes.Dimension> dimensions) {
		super(TITLE);
		this.parent = parent;
		this.dimensions = dimensions;
	}

	@Override
	protected void init() {
		layout.addTitleHeader(title, font);
		list = layout.addToContents(new BiomeList());
		layout.addToFooter(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).build());
		layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
	}

	@Override
	protected void repositionElements() {
		layout.arrangeElements();
		list.updateSize(width, layout);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	private class BiomeList extends ObjectSelectionList<Row> {
		BiomeList() {
			super(SelectedBiomesScreen.this.minecraft, SelectedBiomesScreen.this.width,
					layout.getContentHeight(), layout.getHeaderHeight(), 16);
			List<Row> rows = new ArrayList<>();
			for (SelectedBiomes.Dimension dimension : dimensions) {
				rows.add(new Row(SelectedBiomesCommand.header(dimension), CommonComponents.EMPTY, 0));
				for (SelectedBiomes.Entry biome : dimension.biomes()) {
					rows.add(new Row(biome.name(), biome.percentageText(), 10));
				}
				addStructures(rows, SelectedBiomesCommand.STRUCTURES, dimension.structures());
				addStructures(rows, SelectedBiomesCommand.LOOT, dimension.loot());
				addStructures(rows, SelectedBiomesCommand.MOBS, dimension.mobs());
			}
			replaceEntries(rows);
		}

		private void addStructures(List<Row> rows, Component title, List<SelectedBiomes.Structure> structures) {
			if (!structures.isEmpty()) rows.add(new Row(title, CommonComponents.EMPTY, 10));
			structures.forEach(structure -> rows.add(new Row(structure.name(), structure.level(), 20)));
		}
	}

	private class Row extends ObjectSelectionList.Entry<Row> {
		private final Component text;
		private final Component percentage;
		private final int indent;

		Row(Component text, Component percentage, int indent) {
			this.text = text;
			this.percentage = percentage;
			this.indent = indent;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int y = getContentYMiddle() - 4;
			graphics.text(font, text, getContentX() + 4 + indent, y, -1);
			graphics.text(font, percentage, getContentRight() - 4 - font.width(percentage), y, 0xFF55FF55);
		}

		@Override
		public Component getNarration() {
			return CommonComponents.joinForNarration(text, percentage);
		}
	}
}
