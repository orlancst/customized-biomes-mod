<p align="center"><img src="publish/icon-512.png" width="128" alt="Icono de Customized Biomes Mod"></p>

# Customized Biomes Mod

*[Read in English](README.md)*

> **Beta (1.0.0-beta.1).** El mod funciona, pero algunas partes aún no se han probado a fondo y puede haber fallos. Pronto llegarán correcciones y funciones nuevas. Avisa de cualquier problema que encuentres y haz copia de seguridad de tus mundos.

Mod de Fabric para **Minecraft Java 26.4** que añade un tipo de mundo nuevo, **"Custom +"**. Al crear un mundo decides:

- **Biomas**: cuáles aparecen y **qué porcentaje del mundo** ocupa cada uno.
- **Estructuras**: con qué frecuencia aparece cada una (aldeas, templos, fortalezas, bastiones…).
- **Botín de los cofres**: cuánto botín tienen los cofres de cada estructura.
- **Mobs**: con qué frecuencia aparece cada criatura de forma natural, de 0 % (nunca) a 1000 % (y hasta 10000 % como opción experimental).

Todo se ajusta por separado para el **Overworld**, el **Nether** y el **End**.

## Funciones

### Biomas
- Elige cualquier bioma y dale un porcentaje exacto; los biomas elegidos de cada dimensión deben sumar 100 %.
- **Repartir por igual** divide el 100 % entre los biomas elegidos. Un **candado** protege el porcentaje de un bioma al repartir.
- Los **biomas de cueva** (cuevas frondosas, cuevas de goteo, oscuridad profunda…) van aparte: solo aparecen bajo tierra y no cuentan en el 100 %.
- **Mundo de islas**: un mundo de mar con islas repartidas. Los océanos van en el mar, las playas en la costa y el resto en las islas.
- Las fronteras entre biomas son irregulares y naturales, no líneas rectas.
- Si no eliges ningún bioma en una dimensión, esa dimensión se genera de forma normal.

### Estructuras y botín
- Cada estructura tiene un deslizador de frecuencia de **0 (nunca) a 10 (en todas partes)**; 5 es lo normal y cada paso duplica o reduce a la mitad.
- Los cofres tienen un deslizador de botín de **1 (escaso) a 5 (abundante)**; 3 es lo normal.
- El botón **Random** pone una frecuencia y un botín al azar a cada estructura.
- Las estructuras que no pueden aparecer con los biomas elegidos salen en gris.
- Avisa si tus ajustes impiden llegar al End (sin fortalezas, o sin fortalezas del Nether para los ojos de Ender).

### Mobs
- Un deslizador por mob: 0 %, 10 %, 20 %… 100 % (normal)… 1000 %. Por encima de 1000 % es experimental y se marca en rojo.
- Incluye las apariciones especiales: fantasmas, patrullas, gatos, el vendedor ambulante, los asedios de zombis, y los aldeanos y gólems de hierro de las aldeas.
- Los mobs que no pueden aparecer con los biomas o estructuras elegidos salen en gris.
- No cambia los generadores (spawners), los huevos ni la cría.

### Plantillas
- 9 plantillas incluidas: Era de hielo, Salvaje Oeste, Amazonas, Océano con islas, Cuento de hadas, Terror, Gran bosque, Cordillera y Safari.
- Guarda tus propias plantillas (biomas, estructuras, botín y mobs de las tres dimensiones) para usarlas en otros mundos.

### Dentro del mundo
- El botón **Selected Biomes** del menú de pausa (un jugador) y el comando **`/selected_biomes`** muestran los ajustes del mundo actual.

## Cómo se usa

1. **Un jugador** → **Crear mundo** → pestaña **Mundo**.
2. Pon **Tipo de mundo** en **Custom +** y pulsa **Personalizar**.
3. Usa las pestañas **Overworld / Nether / End** y, en cada una, los botones **Biomes / Structures / Mobs**. **Templates** abre las plantillas.
4. Pulsa **Hecho** y crea el mundo.

> Los ajustes se guardan dentro del mundo al crearlo y no se pueden cambiar después. Los mundos existentes no se ven afectados.

## Instalación

### Requisitos
- Minecraft Java Edition **26.4**
- [Fabric Loader](https://fabricmc.net/use/) **0.20.1** o posterior
- [Fabric API](https://modrinth.com/mod/fabric-api) para 26.4
- Java 25 (viene incluido con el launcher oficial de Minecraft)

### Un jugador
1. Instala Fabric Loader para 26.4 con el [instalador de Fabric](https://fabricmc.net/use/installer/).
2. Copia `customized-biomes-mod-1.0.0-beta.1.jar` y el `.jar` de Fabric API en la carpeta `.minecraft/mods`.
3. Abre el juego con el perfil **Fabric**.

### Servidores
- **Solo el servidor necesita el mod** (y Fabric API). Los jugadores pueden entrar con Minecraft 26.4 normal, sin mods.
- Para usar ajustes personalizados, crea el mundo en un jugador con el mod y copia la carpeta del mundo al servidor (como carpeta `world`, o el nombre de `level-name`).
- También puedes poner `level-type=customized-biomes-mod\:prototipo` en `server.properties` para crear un mundo "Custom +" con los ajustes iniciales.
- Ojo: en 26.4 los servidores nuevos traen `white-list=true` por defecto.

## Comunidad y avisos de fallos

- Avisa de fallos o envía sugerencias: [GitHub Issues](https://github.com/orlancst/customized-biomes-mod/issues)
- Servidor de Discord: https://discord.gg/8M2GrHqkJT

## Apoyo

Si te gusta el mod y quieres apoyar mis proyectos, puedes invitarme a un café en [Ko-fi](https://ko-fi.com/orlancssst). ¡Gracias!

## Idiomas

Inglés, español (España y México), alemán, francés (Francia y Canadá), italiano, portugués (Brasil y Portugal), sueco, danés, noruego, ruso, japonés y coreano.

Si falta algún texto, se muestra en inglés. Los mensajes que un servidor envía a jugadores sin el mod se ven en inglés.

## Limitaciones conocidas

- La forma del terreno (montañas, valles) la decide el generador normal; los biomas no la cambian, salvo en el mundo de islas.
- Los biomas de otros mods deberían salir en la lista si ese mod los etiqueta como biomas del Overworld, Nether o End (aún sin probar). Nunca salen marcados por defecto.
- Porcentajes altos de mobs pueden hacer el juego más lento, sobre todo por encima de 1000 %.

## Compilar el código

```
gradlew build
```

El `.jar` del mod se crea en `build/libs/`.

## Licencia

[MIT](LICENSE).
