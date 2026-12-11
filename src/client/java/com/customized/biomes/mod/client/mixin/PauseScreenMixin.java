package com.customized.biomes.mod.client.mixin;

import com.customized.biomes.mod.SelectedBiomes;
import com.customized.biomes.mod.client.SelectedBiomesScreen;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Añade "Biomas elegidos" al menú de pausa, encima de "Opciones", solo en mundos con biomas personalizados. */
@Mixin(PauseScreen.class)
public class PauseScreenMixin {
	@Inject(
			method = "createPauseMenu",
			at = @At(value = "INVOKE", target = "Ljava/util/Optional;ifPresent(Ljava/util/function/Consumer;)V", shift = At.Shift.AFTER)
	)
	private void customizedBiomes$addButton(CallbackInfo info, @Local GridLayout.RowHelper helper) {
		Minecraft minecraft = Minecraft.getInstance();
		// Solo existe en un jugador (o para quien abre el mundo en LAN); en servidores queda el comando.
		MinecraftServer server = minecraft.getSingleplayerServer();
		if (server == null) return;
		List<SelectedBiomes.Dimension> dimensions = SelectedBiomes.of(server);
		if (dimensions.isEmpty()) return;

		PauseScreen pauseScreen = (PauseScreen) (Object) this;
		helper.addChild(Button.builder(SelectedBiomesScreen.TITLE,
				button -> minecraft.gui.setScreen(new SelectedBiomesScreen(pauseScreen, dimensions))).width(204).build(), 2);
	}
}
