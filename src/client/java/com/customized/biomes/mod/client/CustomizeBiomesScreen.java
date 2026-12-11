package com.customized.biomes.mod.client;

import com.customized.biomes.mod.BiomePercentages;
import com.customized.biomes.mod.CustomStructures;
import com.customized.biomes.mod.CustomizedBiomesMod;
import com.customized.biomes.mod.MobRates;
import com.customized.biomes.mod.SelectedBiomes;
import com.customized.biomes.mod.StructureLevels;
import com.customized.biomes.mod.StructureLoot;
import com.customized.biomes.mod.WeightedBiomeSource;
import com.ibm.icu.text.Collator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.LockIconButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * Pantalla "Personalizar" del tipo de mundo "Custom +": una pestaña por dimensión, con una casilla
 * por bioma y su porcentaje. En cada pestaña los biomas marcados deben sumar exactamente 100,
 * sin contar los de cueva, que van bajo tierra y no ocupan superficie;
 * si no se marca ninguno, esa dimensión usa la generación normal del juego.
 * Tres botones cambian lo que muestra la lista: los biomas; las estructuras de la dimensión, cada una con su
 * frecuencia de 0 a 10 y el botín de sus cofres de 1 a 5; o los mobs, en % de lo que aparecen normalmente.
 */
public class CustomizeBiomesScreen extends Screen {
	public static final ResourceKey<WorldPreset> PRESET =
			ResourceKey.create(Registries.WORLD_PRESET, CustomizedBiomesMod.id("prototipo"));

	private static final String KEY = "createWorld.customize." + CustomizedBiomesMod.MOD_ID + ".";
	private static final Component SEARCH_HINT =
			Component.translatable("createWorld.customize.buffet.search").withStyle(EditBox.SEARCH_HINT_STYLE);
	private static final int BUTTON_WIDTH = 100;
	private static final int PERCENT_WIDTH = 48;
	private static final int SLIDER_WIDTH = 112;
	private static final int LOOT_SLIDER_WIDTH = 84;
	private static final int SMALL_BUTTON_WIDTH = 75; // con estructuras hay un botón más
	private static final int MOB_SLIDER_WIDTH = 150;
	private static final int SEARCH_AREA_HEIGHT = 23;
	private static final int SEARCH_AREA_WIDTH = 310;
	private static final Component NO_CHESTS = Component.translatable(KEY + "no_chests").withStyle(ChatFormatting.DARK_GRAY);
	private static final int TEXT_COLOR = 0xFFE0E0E0;
	private static final int ERROR_COLOR = 0xFFFF5555;

	/** Lo que muestra la lista. */
	private enum View {
		BIOMES, STRUCTURES, MOBS;

		private final Component title = Component.translatable(KEY + "show_" + name().toLowerCase(Locale.ROOT));
	}

	private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, 24, 54);
	private final TabManager tabManager =
			new TabManager(this::addRenderableWidget, this::removeWidget, tab -> refreshStatus(), tab -> {});
	private final CreateWorldScreen parent;
	private final WorldCreationContext settings;

	private List<DimensionTab> tabs = List.of();
	private MenuTabBar tabBar;
	private View view = View.BIOMES;
	private StringWidget status;
	private Button listButton; // actúa sobre toda la lista visible
	private Button randomButton; // solo con las estructuras
	private Button doneButton;
	private Button cancelButton;

	public CustomizeBiomesScreen(CreateWorldScreen parent, WorldCreationContext settings) {
		super(Component.translatable(KEY + "title"));
		this.parent = parent;
		this.settings = settings;
	}

	@Override
	protected void init() {
		LinearLayout footer = layout.addToFooter(LinearLayout.vertical().spacing(5));
		footer.defaultCellSetting().alignHorizontallyCenter();
		status = footer.addChild(new StringWidget(Component.empty(), font));
		LinearLayout buttons = footer.addChild(LinearLayout.horizontal().spacing(5));
		listButton = buttons.addChild(Button.builder(Component.translatable(KEY + "equal"), b -> {
			switch (view) {
				case BIOMES -> currentTab().splitEqually();
				case STRUCTURES -> currentTab().toggleAllStructures();
				case MOBS -> currentTab().toggleAllMobs();
			}
		}).width(BUTTON_WIDTH).build());
		randomButton = buttons.addChild(Button.builder(Component.translatable(KEY + "random"), b -> currentTab().randomizeStructures()).width(SMALL_BUTTON_WIDTH).build());
		randomButton.setTooltip(Tooltip.create(Component.translatable(KEY + "random_note")));
		doneButton = buttons.addChild(Button.builder(CommonComponents.GUI_DONE, b -> done()).width(BUTTON_WIDTH).build());
		cancelButton = buttons.addChild(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).width(BUTTON_WIDTH).build());

		tabs = List.of(
				new DimensionTab(LevelStem.OVERWORLD, NoiseGeneratorSettings.OVERWORLD, BiomeTags.IS_OVERWORLD, null),
				new DimensionTab(LevelStem.NETHER, NoiseGeneratorSettings.NETHER, BiomeTags.IS_NETHER, null),
				new DimensionTab(LevelStem.END, NoiseGeneratorSettings.END, BiomeTags.IS_END, Biomes.THE_END));
		MenuTabBar.Builder tabBarBuilder = MenuTabBar.builder(tabManager, width);
		tabs.forEach(tab -> tabBarBuilder.addTab(tab.name, tab));
		tabBar = tabBarBuilder.build();
		tabBar.setTabTooltip(2, Tooltip.create(Component.translatable(KEY + "end_note")));

		addRenderableWidget(tabBar);
		layout.visitWidgets(widget -> {
			widget.setTabOrderGroup(1);
			addRenderableWidget(widget);
		});
		tabBar.selectTab(0, false);
		refreshStatus();
	}

	@Override
	protected void repositionElements() {
		tabBar.arrangeElements(width);
		int top = tabBar.getRectangle().bottom();
		layout.setHeaderHeight(top);
		layout.arrangeElements();
		tabManager.setTabArea(new ScreenRectangle(0, top, width, height - layout.getFooterHeight() - top));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return tabBar.keyPressed(event) || super.keyPressed(event);
	}

	@Override
	protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
		graphics.blit(GuiPipeline.TEXTURED, CreateWorldScreen.TAB_HEADER_BACKGROUND, 0, 0, 0, 0, width, layout.getHeaderHeight(), 16, 16);
		extractMenuBackground(graphics, 0, layout.getHeaderHeight(), width, height);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	/** Si la elección impide llegar al End, pide confirmación antes de aceptar. */
	private void done() {
		Component problem = endProblem();
		if (problem == null) {
			apply();
			onClose();
			return;
		}
		minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				apply();
				onClose();
			} else {
				minecraft.gui.setScreen(this);
			}
		}, Component.translatable(KEY + "end.title").withStyle(ChatFormatting.RED),
				Component.translatable(KEY + "end.message", problem),
				Component.translatable(KEY + "end.accept"), CommonComponents.GUI_BACK));
	}

	/** Por qué no se podría llegar al End en supervivencia, o null si se puede. */
	private @Nullable Component endProblem() {
		for (DimensionTab tab : tabs) {
			if (tab.isMissing(StructureLevels.STRONGHOLDS)) return Component.translatable(KEY + "end.no_stronghold");
			if (tab.isMissing(StructureLevels.FORTRESS)) return Component.translatable(KEY + "end.no_fortress");
		}
		return null;
	}

	private void show(View newView) {
		view = newView;
		tabs.forEach(tab -> {
			tab.search.setValue("");
			tab.updateViewButtons();
			tab.filter("");
		});
		refreshStatus();
	}

	private DimensionTab currentTab() {
		return (DimensionTab) tabManager.getCurrentTab();
	}

	private void refreshStatus() {
		if (tabBar == null || currentTab() == null) return; // todavía se está construyendo la pantalla
		DimensionTab current = currentTab();
		Component message = !current.isValid() ? current.status() : switch (view) {
			case BIOMES -> current.status();
			case STRUCTURES -> current.structuresStatus();
			case MOBS -> current.mobsStatus();
		};
		if (current.isValid()) {
			// El problema está en otra pestaña: sin este aviso no se entendería por qué "Hecho" está bloqueado.
			Optional<DimensionTab> invalid = tabs.stream().filter(tab -> !tab.isValid()).findFirst();
			if (invalid.isPresent()) {
				message = Component.translatable(KEY + "other_tab", invalid.get().name).withStyle(ChatFormatting.RED);
			}
		}
		status.setMessage(message);
		switch (view) {
			case BIOMES -> {
				listButton.setMessage(Component.translatable(KEY + "equal"));
				listButton.active = !current.unlockedRows().isEmpty();
			}
			case STRUCTURES -> {
				listButton.setMessage(Component.translatable(KEY + (current.enabledStructures() > 0 ? "uncheck_all" : "check_all")));
				listButton.active = !current.structures.isEmpty();
			}
			case MOBS -> {
				listButton.setMessage(Component.translatable(KEY + (current.enabledMobs() > 0 ? "uncheck_all_mobs" : "check_all_mobs")));
				listButton.active = !current.mobs.isEmpty();
			}
		}
		boolean showStructures = view == View.STRUCTURES;
		int buttonWidth = showStructures ? SMALL_BUTTON_WIDTH : BUTTON_WIDTH;
		listButton.setWidth(buttonWidth);
		doneButton.setWidth(buttonWidth);
		cancelButton.setWidth(buttonWidth);
		randomButton.setVisible(showStructures);
		randomButton.setWidth(showStructures ? buttonWidth : 0);
		randomButton.active = current.structures.stream().anyMatch(group -> !group.id().equals(StructureLevels.STRONGHOLDS));
		doneButton.active = tabs.stream().allMatch(DimensionTab::isValid);
		repositionElements();
	}

	/** Se puede guardar como plantilla si todo es correcto y hay algo distinto de lo normal. */
	boolean canSave() {
		return tabs.stream().allMatch(DimensionTab::isValid)
				&& tabs.stream().anyMatch(tab -> !tab.selectedRows().isEmpty() || !tab.levels.isEmpty() || !tab.loot.isEmpty() || !tab.mobRates.isEmpty());
	}

	Map<ResourceKey<LevelStem>, BiomeTemplate.Selection> currentSelection() {
		Map<ResourceKey<LevelStem>, BiomeTemplate.Selection> result = new LinkedHashMap<>();
		tabs.forEach(tab -> result.put(tab.dimension, tab.selection()));
		return result;
	}

	/** Si cargar la plantilla quitaría algún candado: las pestañas que cambia vuelven a crear sus filas. */
	boolean templateRemovesLocks(BiomeTemplate template) {
		return tabs.stream().anyMatch(tab -> template.dimensions().containsKey(tab.dimension)
				&& tab.rows.stream().anyMatch(BiomeRow::isLocked));
	}

	/** Las dimensiones que no estén en la plantilla se quedan como estaban. */
	void load(BiomeTemplate template) {
		for (DimensionTab tab : tabs) {
			BiomeTemplate.Selection selection = template.dimensions().get(tab.dimension);
			if (selection != null) tab.load(selection);
		}
		tabBar.selectTab(0, false);
		refreshStatus();
	}

	private void apply() {
		parent.getUiState().updateDimensions((registries, dimensions) -> {
			WorldDimensions normal = WorldPresets.createNormalWorldDimensions(registries);
			Map<ResourceKey<LevelStem>, LevelStem> result = new HashMap<>(dimensions.dimensions());
			for (DimensionTab tab : tabs) {
				LevelStem normalStem = normal.get(tab.dimension).orElseThrow();
				ChunkGenerator generator = tab.selectedRows().isEmpty() ? normalStem.generator() : tab.createGenerator(registries);
				if (!(tab.levels.isEmpty() && tab.loot.isEmpty() && tab.mobRates.isEmpty()) && generator instanceof NoiseBasedChunkGenerator noiseGenerator) {
					// Se hace una copia: el generador normal es compartido con los demás tipos de mundo.
					generator = new NoiseBasedChunkGenerator(noiseGenerator.getBiomeSource(), noiseGenerator.generatorSettings());
					((CustomStructures) generator).customizedBiomes$setStructureLevels(tab.levels);
					((CustomStructures) generator).customizedBiomes$setLootLevels(tab.loot);
					((CustomStructures) generator).customizedBiomes$setMobRates(new MobRates(tab.mobRates));
				}
				result.put(tab.dimension, new LevelStem(normalStem.type(), generator));
			}
			return new WorldDimensions(result);
		});
	}

	private class DimensionTab extends GridLayoutTab {
		private final ResourceKey<LevelStem> dimension;
		private final ResourceKey<NoiseGeneratorSettings> noise;
		private final Component name;
		private final Optional<Holder<Biome>> centerBiome;
		private final int cellSize;
		private final HolderLookup<Biome> biomes;
		private final TagKey<Biome> tag;
		private final List<BiomeRow> rows = new ArrayList<>();
		private @Nullable IslandsRow islandsRow; // solo en el Overworld
		private final List<StructureLevels.Group> structures;
		private final Map<Identifier, Integer> levels = new TreeMap<>(); // solo los que no son normales
		private final Map<Identifier, Integer> loot = new TreeMap<>(); // igual
		private final List<EntityType<?>> mobs;
		private final Map<Identifier, Integer> mobRates = new TreeMap<>(); // igual
		private final EditBox search;
		private final Map<View, Button> viewButtons = new EnumMap<>(View.class);
		private final Button templatesButton;
		private final BiomeList list;

		/** centerBiome: bioma fijo del centro de la dimensión, que no se ofrece en la lista; puede ser null. */
		DimensionTab(ResourceKey<LevelStem> dimension, ResourceKey<NoiseGeneratorSettings> noise, TagKey<Biome> tag, ResourceKey<Biome> centerBiome) {
			this.dimension = dimension;
			this.noise = noise;
			this.name = SelectedBiomes.dimensionName(dimension);

			this.tag = tag;
			this.biomes = settings.worldgenLoadContext().lookupOrThrow(Registries.BIOME);
			this.centerBiome = Optional.ofNullable(centerBiome).map(biomes::getOrThrow);

			WeightedBiomeSource current = settings.selectedDimensions().get(dimension)
					.map(stem -> stem.generator().getBiomeSource() instanceof WeightedBiomeSource source ? source : null)
					.orElse(null);
			this.cellSize = current != null ? current.cellSize() : WeightedBiomeSource.DEFAULT_CELL_SIZE;
			this.structures = structuresOf(tag);
			this.mobs = List.copyOf(naturalMobs(biomes.listElements().filter(biome -> biome.is(tag)).collect(Collectors.toSet()), structures));
			settings.selectedDimensions().get(dimension).ifPresent(stem -> {
				setLevels(CustomStructures.of(stem.generator()), CustomStructures.lootOf(stem.generator()));
				setMobRates(MobRates.of(stem.generator()));
			});
			this.templatesButton = Button.builder(Component.translatable(KEY + "templates.title"),
					b -> minecraft.gui.setScreen(new TemplatesScreen(CustomizeBiomesScreen.this))).size(textWidth(Component.translatable(KEY + "templates.title")), 16).build();
			int searchWidth = SEARCH_AREA_WIDTH - templatesButton.getWidth() - 4;
			for (View option : View.values()) {
				Button button = Button.builder(option.title, b -> show(option)).size(textWidth(option.title), 16).build();
				viewButtons.put(option, button);
				searchWidth -= button.getWidth() + 4;
			}
			viewButtons.get(View.MOBS).setTooltip(Tooltip.create(Component.translatable(KEY + "mobs_note")));
			updateViewButtons();
			this.search = new EditBox(font, searchWidth, 16, SEARCH_HINT);
			this.search.setHint(SEARCH_HINT);
			this.search.setResponder(this::filter);
			this.list = new BiomeList();
			Map<Holder<Biome>, Integer> percentages = new HashMap<>();
			if (current != null) {
				percentages.putAll(current.percentages());
				percentages.putAll(current.cavePercentages());
			}
			createRows(percentages, current != null && current.islands());
		}

		private int textWidth(Component text) {
			return font.width(text) + 10;
		}

		/** El botón de lo que ya se está viendo queda apagado, como en una pestaña. */
		void updateViewButtons() {
			viewButtons.forEach((option, button) -> button.active = option != view);
		}

		private Set<EntityType<?>> naturalMobs(Set<Holder<Biome>> in, List<StructureLevels.Group> structures) {
			return settings.selectedDimensions().get(dimension)
					.map(stem -> NaturalMobs.find(dimension, stem.type().value(), in, structures)).orElse(Set.of());
		}

		private void setMobRates(MobRates rates) {
			mobRates.clear();
			mobRates.putAll(rates.percentages());
		}

		private void setMobRate(Identifier id, int percentage) {
			if (percentage == MobRates.NORMAL) mobRates.remove(id);
			else mobRates.put(id, percentage);
		}

		private int mobRate(Identifier id) {
			return mobRates.getOrDefault(id, MobRates.NORMAL);
		}

		private int enabledMobs() {
			return (int) mobs.stream().filter(type -> mobRate(EntityType.getKey(type)) != MobRates.NONE).count();
		}

		/** Quita todos, o los devuelve a lo normal si ya estaban todos quitados. */
		void toggleAllMobs() {
			int percentage = enabledMobs() > 0 ? MobRates.NONE : MobRates.NORMAL;
			mobs.forEach(type -> setMobRate(EntityType.getKey(type), percentage));
			filter(search.getValue());
			refreshStatus();
		}

		Component mobsStatus() {
			if (mobRates.values().stream().anyMatch(percentage -> percentage > MobRates.SAFE_MAX)) {
				return Component.translatable(KEY + "mobs_experimental").withStyle(ChatFormatting.RED);
			}
			if (mobRates.values().stream().anyMatch(percentage -> percentage > MobRates.NORMAL)) {
				return Component.translatable(KEY + "mobs_performance").withStyle(ChatFormatting.YELLOW);
			}
			return Component.translatable(KEY + "mobs_total", enabledMobs(), mobs.size()).withStyle(ChatFormatting.GREEN);
		}

		/** Una fila por cada bioma de la dimensión, incluidos los de otros mods. */
		private void createRows(Map<Holder<Biome>, Integer> percentages, boolean islands) {
			rows.clear();
			biomes.listElements()
					.filter(biome -> centerBiome.isEmpty() || !biome.equals(centerBiome.get()))
					.filter(biome -> biome.is(tag) || percentages.containsKey(biome))
					.forEach(biome -> rows.add(new BiomeRow(this, biome, percentages.get(biome))));
			if (dimension == LevelStem.OVERWORLD) islandsRow = new IslandsRow(islands);
			filter(search.getValue());
		}

		BiomeTemplate.Selection selection() {
			Map<Identifier, Integer> percentages = new LinkedHashMap<>();
			selectedRows().forEach(row -> percentages.put(row.biome.key().identifier(), row.percentage().orElseThrow()));
			return new BiomeTemplate.Selection(percentages, islands(), Optional.of(Map.copyOf(levels)), Map.copyOf(loot),
					Optional.of(new MobRates(mobRates)));
		}

		/** Estructuras que pueden aparecer en algún bioma de la dimensión, incluidas las de otros mods. */
		private List<StructureLevels.Group> structuresOf(TagKey<Biome> tag) {
			Set<Holder<Biome>> all = biomes.listElements().filter(biome -> biome.is(tag)).collect(Collectors.toSet());
			return settings.worldgenLoadContext().lookupOrThrow(Registries.STRUCTURE_SET).listElements()
					.flatMap(set -> StructureLevels.groups(set).stream())
					.filter(group -> group.canGenerateIn(all))
					.toList();
		}

		private void setLevels(Map<Identifier, Integer> newLevels, Map<Identifier, Integer> newLoot) {
			levels.clear();
			loot.clear();
			structures.forEach(group -> setLoot(group.id(), newLoot.getOrDefault(group.id(), StructureLoot.NORMAL)));
			structures.forEach(group -> setLevel(group.id(), newLevels.getOrDefault(group.id(), StructureLevels.NORMAL)));
		}

		private void setLevel(Identifier id, int level) {
			if (level == StructureLevels.NORMAL) levels.remove(id);
			else levels.put(id, level);
		}

		private int level(Identifier id) {
			return levels.getOrDefault(id, StructureLevels.NORMAL);
		}

		private void setLoot(Identifier id, int level) {
			if (level == StructureLoot.NORMAL || !StructureLoot.hasChests(id)) loot.remove(id);
			else loot.put(id, level);
		}

		private int loot(Identifier id) {
			return loot.getOrDefault(id, StructureLoot.NORMAL);
		}

		/** Los biomas que tendrá la dimensión con lo marcado ahora. */
		private Set<Holder<Biome>> chosenBiomes() {
			Set<Holder<Biome>> chosen = selectedRows().stream().map(row -> row.biome).collect(Collectors.toSet());
			if (chosen.isEmpty()) return biomes.listElements().filter(biome -> biome.is(tag)).collect(Collectors.toSet());
			centerBiome.ifPresent(chosen::add);
			return chosen;
		}

		private int enabledStructures() {
			return (int) structures.stream().filter(group -> level(group.id()) != StructureLevels.NONE).count();
		}

		/** La estructura es de esta dimensión, pero no aparecerá: está quitada o ningún bioma elegido la admite. */
		private boolean isMissing(Identifier id) {
			return structures.stream().anyMatch(group -> group.id().equals(id)
					&& (level(id) == StructureLevels.NONE || !group.canGenerateIn(chosenBiomes())));
		}

		/** Quita todas, o las devuelve a lo normal (también su botín) si ya estaban todas quitadas. */
		void toggleAllStructures() {
			int level = enabledStructures() > 0 ? StructureLevels.NONE : StructureLevels.NORMAL;
			structures.forEach(group -> setLevel(group.id(), level));
			if (level == StructureLevels.NORMAL) loot.clear();
			filter(search.getValue());
			refreshStatus();
		}

		/**
		 * Frecuencia y botín al azar para cada estructura de la pestaña. Las strongholds no se tocan: las decide el jugador.
		 * Las fortalezas del Nether nunca salen a 0, para no cerrar el camino al End por azar.
		 */
		void randomizeStructures() {
			ThreadLocalRandom random = ThreadLocalRandom.current();
			for (StructureLevels.Group group : structures) {
				if (group.id().equals(StructureLevels.STRONGHOLDS)) continue;
				int lowest = group.id().equals(StructureLevels.FORTRESS) ? 1 : StructureLevels.NONE;
				setLevel(group.id(), random.nextInt(lowest, StructureLevels.MAX + 1));
				setLoot(group.id(), random.nextInt(StructureLoot.MIN, StructureLoot.MAX + 1));
			}
			filter(search.getValue());
			refreshStatus();
		}

		Component structuresStatus() {
			if (!parent.getUiState().isGenerateStructures()) {
				return Component.translatable(KEY + "structures_off").withStyle(ChatFormatting.YELLOW);
			}
			Component problem = endProblem();
			if (problem != null) return problem.copy().withStyle(ChatFormatting.RED);
			return Component.translatable(KEY + "structures_total", enabledStructures(), structures.size()).withStyle(ChatFormatting.GREEN);
		}

		/** Si falta algún bioma (por ejemplo, de un mod quitado), el total mostrará lo que falta para 100. */
		void load(BiomeTemplate.Selection selection) {
			Map<Holder<Biome>, Integer> percentages = new HashMap<>();
			selection.percentages().forEach((id, percentage) ->
					biomes.get(ResourceKey.create(Registries.BIOME, id)).ifPresent(biome -> percentages.put(biome, percentage)));
			// Las plantillas sin estructuras o sin mobs (las incluidas y las antiguas) no tocan lo elegido.
			selection.structures().ifPresent(levels -> setLevels(levels, selection.loot()));
			selection.mobs().ifPresent(this::setMobRates);
			search.setValue("");
			createRows(percentages, selection.islands());
		}

		boolean islands() {
			return islandsRow != null && islandsRow.checkbox.selected();
		}

		private boolean islandsWithoutSea() {
			return islands() && selectedRows().stream().noneMatch(row -> row.biome.is(BiomeTags.IS_OCEAN));
		}

		@Override
		public void visitChildren(Consumer<AbstractWidget> consumer) {
			consumer.accept(search);
			viewButtons.values().forEach(consumer);
			consumer.accept(templatesButton);
			consumer.accept(list);
		}

		@Override
		public void doLayout(ScreenRectangle area) {
			int x = area.left() + (area.width() - SEARCH_AREA_WIDTH) / 2;
			List<AbstractWidget> bar = new ArrayList<>(List.of(search));
			bar.addAll(viewButtons.values());
			bar.add(templatesButton);
			for (AbstractWidget widget : bar) {
				widget.setPosition(x, area.top() + 4);
				x += widget.getWidth() + 4;
			}
			list.updateSizeAndPosition(area.width(), area.height() - SEARCH_AREA_HEIGHT, area.left(), area.top() + SEARCH_AREA_HEIGHT);
		}

		/** Muestra los biomas que coinciden con la búsqueda, con los elegidos al principio de su sección; o las estructuras o los mobs. */
		private void filter(String text) {
			if (view != View.BIOMES) {
				if (view == View.STRUCTURES) showStructures(text);
				else showMobs(text);
				return;
			}
			rows.sort(Comparator.comparing((BiomeRow row) -> !row.isSelected())
					.thenComparing(row -> row.name.getString(), Collator.getInstance(Locale.getDefault())));
			String wanted = text.trim().toLowerCase(Locale.ROOT);
			List<Row> visible = new ArrayList<>();
			if (islandsRow != null) visible.add(islandsRow);
			List<BiomeRow> found = rows.stream().filter(row -> row.name.getString().toLowerCase(Locale.ROOT).contains(wanted)).toList();
			if (dimension == LevelStem.OVERWORLD) {
				for (Section section : Section.values()) {
					List<BiomeRow> inSection = found.stream().filter(row -> row.section == section).toList();
					if (inSection.isEmpty()) continue;
					visible.add(new HeaderRow(section.title));
					visible.addAll(inSection);
				}
			} else {
				visible.addAll(found);
			}
			list.replaceEntries(visible);
			list.setScrollAmount(0);
		}

		/** Las que no pueden aparecer con los biomas elegidos van al final, en gris. */
		private void showStructures(String text) {
			Set<Holder<Biome>> chosen = chosenBiomes();
			String wanted = text.trim().toLowerCase(Locale.ROOT);
			List<Row> visible = new ArrayList<>();
			visible.add(new StructureHeaderRow());
			structures.stream()
					.map(group -> new StructureRow(this, group.id(), group.canGenerateIn(chosen)))
					.filter(row -> row.name.getString().toLowerCase(Locale.ROOT).contains(wanted))
					.sorted(Comparator.comparing((StructureRow row) -> !row.possible)
							.thenComparing(row -> row.name.getString(), Collator.getInstance(Locale.getDefault())))
					.forEach(visible::add);
			list.replaceEntries(visible);
			list.setScrollAmount(0);
		}

		/** Por secciones. Los que no aparecen en ninguno de los biomas y estructuras elegidos van al final, en gris. */
		private void showMobs(String text) {
			Set<Holder<Biome>> chosen = chosenBiomes();
			boolean withStructures = parent.getUiState().isGenerateStructures();
			Set<EntityType<?>> possible = naturalMobs(chosen, structures.stream()
					.filter(group -> withStructures && level(group.id()) != StructureLevels.NONE && group.canGenerateIn(chosen)).toList());
			String wanted = text.trim().toLowerCase(Locale.ROOT);
			List<MobRow> found = mobs.stream()
					.map(type -> new MobRow(this, type, possible.contains(type)))
					.filter(row -> row.name.getString().toLowerCase(Locale.ROOT).contains(wanted))
					.sorted(Comparator.comparing((MobRow row) -> !row.possible)
							.thenComparing(row -> row.name.getString(), Collator.getInstance(Locale.getDefault())))
					.toList();
			List<Row> visible = new ArrayList<>();
			for (MobSection section : MobSection.values()) {
				List<MobRow> inSection = found.stream().filter(row -> row.section == section).toList();
				if (inSection.isEmpty()) continue;
				visible.add(new HeaderRow(section.title));
				visible.addAll(inSection);
			}
			list.replaceEntries(visible);
			list.setScrollAmount(0);
		}

		List<BiomeRow> selectedRows() {
			return rows.stream().filter(BiomeRow::isSelected).toList();
		}

		/** Biomas marcados de la superficie (false) o de cueva (true). */
		private List<BiomeRow> selectedRows(boolean caves) {
			return selectedRows().stream().filter(row -> row.cave == caves).toList();
		}

		private int total(boolean caves) {
			return selectedRows(caves).stream().mapToInt(row -> row.percentage().orElse(0)).sum();
		}

		boolean isValid() {
			if (islandsWithoutSea()) return false;
			List<BiomeRow> selected = selectedRows();
			return selected.isEmpty()
					|| selected.stream().allMatch(BiomeRow::isValid)
					&& total(false) == BiomePercentages.TOTAL && total(true) <= BiomePercentages.TOTAL;
		}

		/** Biomas de superficie marcados que "Repartir por igual" puede cambiar. */
		List<BiomeRow> unlockedRows() {
			return selectedRows(false).stream().filter(row -> !row.isLocked()).toList();
		}

		/** Los biomas con candado conservan su porcentaje; el resto hasta 100 se reparte entre los demás. */
		void splitEqually() {
			List<BiomeRow> free = unlockedRows();
			int locked = selectedRows(false).stream().filter(BiomeRow::isLocked).mapToInt(row -> row.percentage().orElse(0)).sum();
			int[] percentages = BiomePercentages.split(BiomePercentages.TOTAL - locked, free.size());
			for (int i = 0; i < percentages.length; i++) free.get(i).setPercentage(percentages[i]);
			refreshStatus();
		}

		Component status() {
			List<BiomeRow> selected = selectedRows();
			int total = total(false);
			if (islandsWithoutSea()) {
				return Component.translatable(KEY + "islands_need_sea").withStyle(ChatFormatting.RED);
			}
			if (selected.isEmpty()) {
				return Component.translatable(KEY + "vanilla").withStyle(ChatFormatting.GRAY);
			}
			if (!selected.stream().allMatch(BiomeRow::isValid)) {
				return Component.translatable(KEY + "invalid").withStyle(ChatFormatting.RED);
			}
			if (selectedRows(false).isEmpty()) {
				return Component.translatable(KEY + "only_caves").withStyle(ChatFormatting.RED);
			}
			if (total(true) > BiomePercentages.TOTAL) {
				return Component.translatable(KEY + "caves_excess", BiomePercentages.format(total(true))).withStyle(ChatFormatting.RED);
			}
			if (total < BiomePercentages.TOTAL) {
				return Component.translatable(KEY + "missing", BiomePercentages.format(total),
						BiomePercentages.format(BiomePercentages.TOTAL - total)).withStyle(ChatFormatting.YELLOW);
			}
			if (total > BiomePercentages.TOTAL) {
				return Component.translatable(KEY + "excess", BiomePercentages.format(total),
						BiomePercentages.format(total - BiomePercentages.TOTAL)).withStyle(ChatFormatting.RED);
			}
			return Component.translatable(KEY + "total", selected.size()).withStyle(ChatFormatting.GREEN);
		}

		ChunkGenerator createGenerator(HolderLookup.Provider registries) {
			return new NoiseBasedChunkGenerator(
					new WeightedBiomeSource(entries(false), cellSize, centerBiome, islands(), entries(true)),
					registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(noise));
		}

		private List<WeightedBiomeSource.Entry> entries(boolean caves) {
			// Orden fijo por id: la misma elección con la misma semilla da siempre el mismo mundo.
			return selectedRows(caves).stream()
					.sorted(Comparator.comparing(row -> row.biome.key().identifier().toString()))
					.map(row -> new WeightedBiomeSource.Entry(row.biome, row.percentage().orElseThrow()))
					.toList();
		}
	}

	private class BiomeList extends ContainerObjectSelectionList<Row> {
		BiomeList() {
			super(CustomizeBiomesScreen.this.minecraft, CustomizeBiomesScreen.this.width,
					layout.getContentHeight(), layout.getHeaderHeight(), 24);
		}

		@Override
		public int getRowWidth() {
			return view != View.BIOMES ? Math.min(340, CustomizeBiomesScreen.this.width - 30) : 280;
		}
	}

	private abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
		@Override
		public abstract List<? extends AbstractWidget> children();

		@Override
		public List<? extends AbstractWidget> narratables() {
			return children();
		}
	}

	/** Secciones de la lista de biomas del Overworld. */
	private enum Section {
		SURFACE, OCEAN, UNDERGROUND;

		private final Component title = Component.translatable(KEY + "section." + name().toLowerCase(Locale.ROOT));

		static Section of(Holder<Biome> biome) {
			if (biome.is(BiomeTags.IS_CAVE)) return UNDERGROUND;
			return biome.is(BiomeTags.IS_OCEAN) ? OCEAN : SURFACE;
		}
	}

	/** Secciones de la lista de mobs. */
	private enum MobSection {
		MONSTERS, ANIMALS, WATER;

		private final Component title = Component.translatable(KEY + "mob_section." + name().toLowerCase(Locale.ROOT));

		static MobSection of(EntityType<?> type) {
			return switch (type.getCategory()) {
				case MONSTER -> MONSTERS;
				case AXOLOTLS, UNDERGROUND_WATER_CREATURE, WATER_CREATURE, WATER_AMBIENT -> WATER;
				default -> ANIMALS;
			};
		}
	}

	/** Título de una sección de la lista. */
	private class HeaderRow extends Row {
		private final Component title;

		HeaderRow(Component title) {
			this.title = title.copy().withStyle(ChatFormatting.GOLD);
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			graphics.centeredText(font, title, getContentX() + getContentWidth() / 2, getContentBottom() - 11, -1);
		}

		@Override
		public List<? extends AbstractWidget> children() {
			return List.of();
		}
	}

	/** Títulos de las columnas de deslizadores. */
	private class StructureHeaderRow extends Row {
		private final Component frequency = Component.translatable(KEY + "column.frequency").withStyle(ChatFormatting.GOLD);
		private final Component loot = Component.translatable(KEY + "column.loot").withStyle(ChatFormatting.GOLD);

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int y = getContentBottom() - 11;
			graphics.centeredText(font, frequency, getContentRight() - LOOT_SLIDER_WIDTH - 4 - SLIDER_WIDTH / 2, y, -1);
			graphics.centeredText(font, loot, getContentRight() - LOOT_SLIDER_WIDTH / 2, y, -1);
		}

		@Override
		public List<? extends AbstractWidget> children() {
			return List.of();
		}
	}

	/** Casilla "Mundo de islas": cambia el relieve, no solo los biomas. */
	private class IslandsRow extends Row {
		private final Checkbox checkbox;

		IslandsRow(boolean selected) {
			checkbox = Checkbox.builder(Component.translatable(KEY + "islands").withStyle(ChatFormatting.AQUA), font)
					.maxWidth(270)
					.selected(selected)
					.onValueChange((box, value) -> refreshStatus())
					.build();
			checkbox.setTooltip(Tooltip.create(Component.translatable(KEY + "islands_note")));
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			checkbox.setPosition(getContentX(), getContentYMiddle() - checkbox.getHeight() / 2);
			checkbox.extractRenderState(graphics);
		}

		@Override
		public List<? extends AbstractWidget> children() {
			return List.of(checkbox);
		}
	}

	private class BiomeRow extends Row {
		private final DimensionTab tab;
		private final Holder.Reference<Biome> biome;
		private final boolean cave;
		private final Section section;
		private final Component name;
		private final Checkbox checkbox;
		private final EditBox input;
		private final @Nullable LockIconButton lock; // solo en los de superficie: "Repartir por igual" no toca las cuevas

		BiomeRow(DimensionTab tab, Holder.Reference<Biome> biome, Integer percentage) {
			this.tab = tab;
			this.biome = biome;
			this.cave = biome.is(BiomeTags.IS_CAVE);
			this.section = Section.of(biome);
			this.name = SelectedBiomes.biomeName(biome); // las cuevas ya van bajo su título "Underground"

			this.checkbox = Checkbox.builder(name, font)
					.maxWidth(cave ? 205 : 180)
					.selected(percentage != null)
					.onValueChange((box, selected) -> onToggled(selected))
					.build();
			if (cave) checkbox.setTooltip(Tooltip.create(Component.translatable(KEY + "caves_note")));
			this.lock = cave ? null : new LockIconButton(0, 0, button -> ((LockIconButton) button).setLocked(!((LockIconButton) button).isLocked()));
			if (lock != null) lock.setTooltip(Tooltip.create(Component.translatable(KEY + "lock_note")));
			this.input = new EditBox(font, PERCENT_WIDTH, 18, Component.translatable(KEY + "percentage", name));
			this.input.setMaxLength(6);
			this.input.setValue(percentage == null ? "" : BiomePercentages.format(percentage));
			this.input.setEditable(percentage != null);
			this.input.setResponder(text -> {
				updateColor();
				refreshStatus();
			});
		}

		private void onToggled(boolean selected) {
			input.setEditable(selected);
			if (selected) {
				// Empieza con lo que falte para llegar a 100.
				setPercentage(Math.max(0, BiomePercentages.TOTAL - tab.total(cave)));
			} else {
				input.setValue("");
				if (lock != null) lock.setLocked(false);
			}
			refreshStatus();
		}

		boolean isSelected() {
			return checkbox.selected();
		}

		boolean isLocked() {
			return lock != null && isSelected() && lock.isLocked();
		}

		OptionalInt percentage() {
			return BiomePercentages.parse(input.getValue());
		}

		boolean isValid() {
			return percentage().orElse(0) > 0;
		}

		void setPercentage(int hundredths) {
			input.setValue(BiomePercentages.format(hundredths));
			input.moveCursorToStart(false);
		}

		private void updateColor() {
			input.setTextColor(isValid() ? TEXT_COLOR : ERROR_COLOR);
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int middle = getContentYMiddle();
			checkbox.setPosition(getContentX(), middle - checkbox.getHeight() / 2);
			checkbox.extractRenderState(graphics);
			if (isSelected()) {
				input.setPosition(getContentRight() - PERCENT_WIDTH - 12, middle - input.getHeight() / 2);
				input.extractRenderState(graphics);
				graphics.text(font, "%", getContentRight() - 8, middle - 4, -1);
				if (lock != null) {
					lock.setPosition(input.getX() - lock.getWidth() - 4, middle - lock.getHeight() / 2);
					lock.extractRenderState(graphics);
				}
			}
		}

		@Override
		public List<? extends AbstractWidget> children() {
			if (!isSelected()) return List.of(checkbox);
			return lock == null ? List.of(checkbox, input) : List.of(checkbox, lock, input);
		}
	}

	/** Una estructura: casilla para quitarla o ponerla, su frecuencia de 0 a 10 y el botín de sus cofres de 1 a 5. */
	private class StructureRow extends Row {
		private final DimensionTab tab;
		private final Identifier id;
		private final boolean possible;
		private final Component name;
		private final LevelSlider slider;
		private final @Nullable LevelSlider lootSlider; // null si no tiene cofres
		private Checkbox checkbox;

		StructureRow(DimensionTab tab, Identifier id, boolean possible) {
			this.tab = tab;
			this.id = id;
			this.possible = possible;
			this.name = StructureLevels.name(id);
			this.slider = new LevelSlider(SLIDER_WIDTH, StructureLevels.NONE, StructureLevels.MAX, tab.level(id),
					StructureLevels::levelName, this::onSlider);
			this.lootSlider = !StructureLoot.hasChests(id) ? null
					: new LevelSlider(LOOT_SLIDER_WIDTH, StructureLoot.MIN, StructureLoot.MAX, tab.loot(id),
							StructureLoot::levelName, level -> tab.setLoot(id, level));
			updateLootSlider();
			this.checkbox = createCheckbox();
		}

		/** La casilla del juego no se puede marcar desde el código, así que se crea otra. */
		private Checkbox createCheckbox() {
			Checkbox box = Checkbox.builder(possible ? name : name.copy().withStyle(ChatFormatting.DARK_GRAY), font)
					.maxWidth(tab.list.getRowWidth() - SLIDER_WIDTH - LOOT_SLIDER_WIDTH - 14)
					.selected(tab.level(id) != StructureLevels.NONE)
					.onValueChange((b, selected) -> {
						int level = selected ? StructureLevels.NORMAL : StructureLevels.NONE;
						tab.setLevel(id, level);
						slider.show(level);
						updateLootSlider();
						refreshStatus();
					})
					.build();
			if (!possible) box.setTooltip(Tooltip.create(Component.translatable(KEY + "structure_impossible")));
			return box;
		}

		/** Si la estructura no aparece, su botín da igual. */
		private void updateLootSlider() {
			if (lootSlider != null) lootSlider.active = tab.level(id) != StructureLevels.NONE;
		}

		private void onSlider(int level) {
			tab.setLevel(id, level);
			updateLootSlider();
			if (checkbox.selected() != (level != StructureLevels.NONE)) checkbox = createCheckbox();
			refreshStatus();
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int middle = getContentYMiddle();
			checkbox.setPosition(getContentX(), middle - checkbox.getHeight() / 2);
			checkbox.extractRenderState(graphics);
			int lootLeft = getContentRight() - LOOT_SLIDER_WIDTH;
			slider.setPosition(lootLeft - 4 - SLIDER_WIDTH, middle - slider.getHeight() / 2);
			slider.extractRenderState(graphics);
			if (lootSlider != null) {
				lootSlider.setPosition(lootLeft, middle - lootSlider.getHeight() / 2);
				lootSlider.extractRenderState(graphics);
			} else {
				graphics.centeredText(font, NO_CHESTS, lootLeft + LOOT_SLIDER_WIDTH / 2, middle - 4, -1);
			}
		}

		@Override
		public List<? extends AbstractWidget> children() {
			return lootSlider == null ? List.of(checkbox, slider) : List.of(checkbox, slider, lootSlider);
		}
	}

	/** Un mob: casilla para quitarlo o ponerlo y su porcentaje respecto a lo normal. */
	private class MobRow extends Row {
		/** Paradas del deslizador: de 10 en 10 hasta lo normal y más separadas por encima; más de 1000 es experimental. */
		private static final int[] STOPS =
				{0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 125, 150, 175, 200, 250, 300, 400, 500, 600, 700, 800, 900, 1000,
					1500, 2000, 3000, 5000, 7500, 10000};

		private final DimensionTab tab;
		private final Identifier id;
		private final boolean possible;
		private final MobSection section;
		private final Component name;
		private final LevelSlider slider;
		private Checkbox checkbox;

		MobRow(DimensionTab tab, EntityType<?> type, boolean possible) {
			this.tab = tab;
			this.id = EntityType.getKey(type);
			this.possible = possible;
			this.section = MobSection.of(type);
			this.name = type.getDescription();
			this.slider = new LevelSlider(MOB_SLIDER_WIDTH, 0, STOPS.length - 1, stopOf(tab.mobRate(id)), stop -> text(STOPS[stop]), this::onSlider);
			this.checkbox = createCheckbox();
		}

		/** La parada más cercana: una plantilla editada a mano puede tener cualquier valor. */
		private static int stopOf(int percentage) {
			int best = 0;
			for (int i = 1; i < STOPS.length; i++) {
				if (Math.abs(STOPS[i] - percentage) < Math.abs(STOPS[best] - percentage)) best = i;
			}
			return best;
		}

		private static Component text(int percentage) {
			if (percentage == MobRates.NONE) return Component.translatable(KEY + "mob_none");
			if (percentage == MobRates.NORMAL) return Component.translatable(KEY + "mob_normal");
			Component text = MobRates.percentageText(percentage);
			if (percentage > MobRates.SAFE_MAX) return text.copy().withStyle(ChatFormatting.RED);
			return percentage > MobRates.NORMAL ? text.copy().withStyle(ChatFormatting.YELLOW) : text;
		}

		private Checkbox createCheckbox() {
			Checkbox box = Checkbox.builder(possible ? name : name.copy().withStyle(ChatFormatting.DARK_GRAY), font)
					.maxWidth(tab.list.getRowWidth() - MOB_SLIDER_WIDTH - 10)
					.selected(tab.mobRate(id) != MobRates.NONE)
					.onValueChange((b, selected) -> {
						int percentage = selected ? MobRates.NORMAL : MobRates.NONE;
						tab.setMobRate(id, percentage);
						slider.show(stopOf(percentage));
						refreshStatus();
					})
					.build();
			if (!possible) box.setTooltip(Tooltip.create(Component.translatable(KEY + "mob_impossible")));
			return box;
		}

		private void onSlider(int stop) {
			tab.setMobRate(id, STOPS[stop]);
			if (checkbox.selected() != (STOPS[stop] != MobRates.NONE)) checkbox = createCheckbox();
			refreshStatus();
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int middle = getContentYMiddle();
			checkbox.setPosition(getContentX(), middle - checkbox.getHeight() / 2);
			checkbox.extractRenderState(graphics);
			slider.setPosition(getContentRight() - MOB_SLIDER_WIDTH, middle - slider.getHeight() / 2);
			slider.extractRenderState(graphics);
		}

		@Override
		public List<? extends AbstractWidget> children() {
			return List.of(checkbox, slider);
		}
	}

	/** Deslizador que solo se para en los niveles enteros, de min a max. */
	private static class LevelSlider extends AbstractSliderButton {
		private final int min;
		private final int max;
		private final IntFunction<Component> levelName;
		private final IntConsumer onChange;
		private int level;

		LevelSlider(int width, int min, int max, int level, IntFunction<Component> levelName, IntConsumer onChange) {
			super(0, 0, width, 18, levelName.apply(level), (level - min) / (double) (max - min));
			this.min = min;
			this.max = max;
			this.level = level;
			this.levelName = levelName;
			this.onChange = onChange;
		}

		private double valueOf(int wanted) {
			return (wanted - min) / (double) (max - min);
		}

		/** Cambia lo que se ve sin avisar a onChange. */
		void show(int newLevel) {
			level = newLevel;
			value = valueOf(level);
			updateMessage();
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			// Con las flechas el juego mueve un píxel; aquí, un nivel.
			if (canChangeValue && (event.isLeft() || event.isRight())) {
				setValue(valueOf(level + (event.isLeft() ? -1 : 1)));
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		protected void applyValue() {
			int newLevel = min + (int) Math.round(value * (max - min));
			value = valueOf(newLevel);
			if (newLevel == level) return;
			level = newLevel;
			onChange.accept(level);
		}

		@Override
		protected void updateMessage() {
			setMessage(levelName.apply(level));
		}
	}
}
