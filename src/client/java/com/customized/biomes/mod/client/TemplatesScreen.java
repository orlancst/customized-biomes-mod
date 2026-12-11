package com.customized.biomes.mod.client;

import com.customized.biomes.mod.CustomizedBiomesMod;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lista de plantillas: cargar una, guardar la selección actual con un nombre o borrar una propia. */
public class TemplatesScreen extends Screen {
	private static final String KEY = "createWorld.customize." + CustomizedBiomesMod.MOD_ID + ".templates.";
	private static final int BUTTON_WIDTH = 100;

	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 44, 33);
	private final CustomizeBiomesScreen parent;
	private final List<BiomeTemplate> saved = new ArrayList<>(TemplateStorage.load());

	private StringWidget titleWidget;
	private EditBox nameBox;
	private TemplateList list;
	private Button saveButton;
	private Button loadButton;
	private Button deleteButton;

	public TemplatesScreen(CustomizeBiomesScreen parent) {
		super(Component.translatable(KEY + "title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		LinearLayout header = layout.addToHeader(LinearLayout.vertical().spacing(4));
		header.defaultCellSetting().alignHorizontallyCenter();
		titleWidget = header.addChild(new StringWidget(title, font));
		LinearLayout saveRow = header.addChild(LinearLayout.horizontal().spacing(6));
		nameBox = saveRow.addChild(new EditBox(font, 172, 18, Component.translatable(KEY + "name")));
		nameBox.setHint(Component.translatable(KEY + "name").withStyle(EditBox.SEARCH_HINT_STYLE));
		nameBox.setMaxLength(32);
		nameBox.setResponder(text -> updateButtons());
		saveButton = saveRow.addChild(Button.builder(Component.translatable(KEY + "save"), b -> saveCurrent()).size(BUTTON_WIDTH, 18).build());
		if (!parent.canSave()) saveButton.setTooltip(Tooltip.create(Component.translatable(KEY + "cannot_save")));

		list = layout.addToContents(new TemplateList());

		LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(5));
		loadButton = footer.addChild(Button.builder(Component.translatable(KEY + "load"), b -> loadSelected()).width(BUTTON_WIDTH).build());
		deleteButton = footer.addChild(Button.builder(Component.translatable(KEY + "delete"), b -> confirmDelete()).width(BUTTON_WIDTH).build());
		footer.addChild(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).width(BUTTON_WIDTH).build());

		layout.visitWidgets(this::addRenderableWidget);
		refreshList(null);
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

	private void refreshList(@Nullable BiomeTemplate selected) {
		List<Row> rows = new ArrayList<>();
		BiomeTemplate.BUILT_IN.forEach(template -> rows.add(new Row(template, false)));
		saved.forEach(template -> rows.add(new Row(template, true)));
		list.replaceEntries(rows);
		list.setSelected(rows.stream().filter(row -> row.template == selected).findFirst().orElse(null));
		updateButtons();
	}

	private void updateButtons() {
		if (list == null || deleteButton == null) return; // todavía se está construyendo la pantalla
		String name = nameBox.getValue().trim();
		boolean exists = saved.stream().anyMatch(template -> template.name().equals(name));
		saveButton.setMessage(Component.translatable(KEY + (exists ? "overwrite" : "save")));
		saveButton.active = !name.isEmpty() && parent.canSave();
		Row selected = list.getSelected();
		loadButton.active = selected != null;
		deleteButton.active = selected != null && selected.own;
	}

	private void loadSelected() {
		Row selected = list.getSelected();
		if (selected == null) return;
		if (!parent.templateRemovesLocks(selected.template)) {
			parent.load(selected.template);
			onClose();
			return;
		}
		minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				parent.load(selected.template);
				onClose();
			} else {
				minecraft.gui.setScreen(this);
			}
		}, Component.translatable(KEY + "locks_title"), Component.translatable(KEY + "locks_message")));
	}

	private void saveCurrent() {
		BiomeTemplate template = new BiomeTemplate(nameBox.getValue().trim(), parent.currentSelection());
		List<BiomeTemplate> updated = new ArrayList<>(saved);
		updated.removeIf(other -> other.name().equals(template.name()));
		updated.add(template);
		updated.sort(Comparator.comparing(BiomeTemplate::name, String.CASE_INSENSITIVE_ORDER));
		if (store(updated)) {
			nameBox.setValue("");
			refreshList(template);
		}
	}

	private void confirmDelete() {
		Row selected = list.getSelected();
		if (selected == null || !selected.own) return;
		minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
			minecraft.gui.setScreen(this);
			if (!confirmed) return;
			List<BiomeTemplate> updated = new ArrayList<>(saved);
			updated.remove(selected.template);
			if (store(updated)) refreshList(null);
		}, Component.translatable(KEY + "delete_question"), Component.literal(selected.template.name())));
	}

	/** Solo cambia la lista en memoria si se pudo escribir en el disco. */
	private boolean store(List<BiomeTemplate> updated) {
		try {
			TemplateStorage.save(updated);
		} catch (IOException e) {
			CustomizedBiomesMod.LOGGER.error("No se pudieron guardar las plantillas", e);
			titleWidget.setMessage(Component.translatable(KEY + "save_failed").withStyle(ChatFormatting.RED));
			repositionElements();
			return false;
		}
		saved.clear();
		saved.addAll(updated);
		return true;
	}

	private class TemplateList extends ObjectSelectionList<Row> {
		TemplateList() {
			super(TemplatesScreen.this.minecraft, TemplatesScreen.this.width,
					layout.getContentHeight(), layout.getHeaderHeight(), 18);
		}

		@Override
		public int getRowWidth() {
			return 280;
		}

		@Override
		public void setSelected(@Nullable Row selected) {
			super.setSelected(selected);
			updateButtons();
		}
	}

	private class Row extends ObjectSelectionList.Entry<Row> {
		private final BiomeTemplate template;
		private final boolean own;
		private final Component name;
		private final Component detail;

		Row(BiomeTemplate template, boolean own) {
			this.template = template;
			this.own = own;
			this.name = own ? Component.literal(template.name()) : Component.translatable(KEY + "built_in." + template.name());
			this.detail = Component.translatable(KEY + (own ? "own_detail" : "built_in_detail"), template.biomeCount());
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int y = getContentYMiddle() - 4;
			graphics.text(font, name, getContentX() + 4, y, own ? 0xFFFFFF55 : -1);
			graphics.text(font, detail, getContentRight() - 4 - font.width(detail), y, 0xFFAAAAAA);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (!event.isLeftMouse()) return false;
			list.setSelected(this);
			if (doubleClick) loadSelected();
			return true;
		}

		@Override
		public Component getNarration() {
			return Component.translatable("narrator.select", CommonComponents.joinForNarration(name, detail));
		}
	}
}
