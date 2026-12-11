package com.customized.biomes.mod;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.List;

/** /selected_biomes: muestra en el chat los biomas del mundo. No necesita trucos ni modifica nada. */
public final class SelectedBiomesCommand {
	private static final String KEY = "commands." + CustomizedBiomesMod.MOD_ID + ".selected_biomes.";

	public static final Component STRUCTURES = ModText.tr(KEY + "structures").withStyle(ChatFormatting.AQUA);
	public static final Component LOOT = ModText.tr(KEY + "loot").withStyle(ChatFormatting.AQUA);
	public static final Component MOBS = ModText.tr(KEY + "mobs").withStyle(ChatFormatting.AQUA);

	private SelectedBiomesCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("selected_biomes").executes(context -> show(context.getSource())));
	}

	private static int show(CommandSourceStack source) {
		List<SelectedBiomes.Dimension> dimensions = SelectedBiomes.of(source.getServer());
		if (dimensions.isEmpty()) {
			source.sendFailure(ModText.tr(KEY + "none"));
			return 0;
		}
		int total = 0;
		for (SelectedBiomes.Dimension dimension : dimensions) {
			source.sendSystemMessage(header(dimension));
			for (SelectedBiomes.Entry biome : dimension.biomes()) {
				source.sendSystemMessage(Component.literal("- ").append(biome.name()).append(": ")
						.append(biome.percentageText().copy().withStyle(ChatFormatting.GREEN)));
			}
			showStructures(source, STRUCTURES, dimension.structures());
			showStructures(source, LOOT, dimension.loot());
			showStructures(source, MOBS, dimension.mobs());
			total += dimension.biomes().size() + dimension.structures().size() + dimension.loot().size() + dimension.mobs().size();
		}
		return total;
	}

	private static void showStructures(CommandSourceStack source, Component title, List<SelectedBiomes.Structure> structures) {
		if (!structures.isEmpty()) source.sendSystemMessage(title);
		for (SelectedBiomes.Structure structure : structures) {
			source.sendSystemMessage(Component.literal("- ").append(structure.name()).append(": ")
					.append(structure.level().copy().withStyle(ChatFormatting.GREEN)));
		}
	}

	/** "Nether (biomas: 3)", o "Nether: generación normal" si no se personalizó. */
	public static Component header(SelectedBiomes.Dimension dimension) {
		return dimension.biomes().isEmpty()
				? ModText.tr(KEY + "vanilla", dimension.name()).withStyle(ChatFormatting.GRAY)
				: ModText.tr(KEY + "title", dimension.name(), dimension.biomes().size()).withStyle(ChatFormatting.GOLD);
	}
}
