package com.customized.biomes.mod.client.mixin;

import com.customized.biomes.mod.client.CustomizeBiomesScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.Optional;

/**
 * Activa el botón "Personalizar" para nuestro tipo de mundo. El juego busca la pantalla
 * en PresetEditor.EDITORS, que es un mapa que no se puede modificar; interceptamos la búsqueda.
 */
@Mixin(WorldCreationUiState.class)
public class WorldCreationUiStateMixin {
	@WrapOperation(
			method = {"getPresetEditor", "updatePresetLists"},
			at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;")
	)
	private Object customizedBiomes$findEditor(Map<?, ?> editors, Object key, Operation<Object> original) {
		if (Optional.of(CustomizeBiomesScreen.PRESET).equals(key)) {
			return (PresetEditor) CustomizeBiomesScreen::new;
		}
		return original.call(editors, key);
	}
}
