# Contexto del proyecto: mod "customized-biomes-mod"

Este archivo resume la conversación previa con Claude (chat) para que Claude Code continúe desde aquí sin perder contexto.

## Sobre la persona
- Habla español. Responder siempre en español.
- No tenía conocimientos previos de modding ni (probablemente) de Java: explicar paso a paso, indicando en qué archivo/carpeta va cada cosa y cómo hacerlo en IntelliJ IDEA.
- Prefiere que no se le entregue código "de memoria" que no compile: verificar siempre contra las clases reales de Minecraft 26.4 (el juego viene sin ofuscar; se puede leer el código en IntelliJ con Ctrl+N).

## Objetivo del mod
Al crear un mundo en Minecraft Java 26.4, el jugador puede personalizar:
1. **Biomas**: elegir qué biomas aparecen y la **probabilidad** de cada uno (porcentaje de superficie del mundo).
2. **Estructuras**: elegir cuáles pueden aparecer.

## Entorno (ya funcionando)
- Minecraft Java 26.4 (salió el 2026-12-08). Requiere **Java 25**.
- Cargador: **Fabric** (NeoForge no tenía build para 26.4 al empezar). Loom 1.19, Gradle 9.8.0, Fabric Loader 0.20.1, Fabric API 0.169.2+26.4 (los configura la plantilla de fabricmc.net/develop).
- IDE: IntelliJ IDEA con el plugin de Claude Code.
- Mod id: `customized-biomes-mod`. La clase principal está en `fabric.mod.json` → `entrypoints` → `main`.
- Cliente de pruebas: configuración "Minecraft Client" de Gradle (`runClient`).
- Normal en desarrollo, ignorar: error `MinecraftClientHttpException ... status=401` (sesión de desarrollo sin cuenta). Fabric no trae menú "Mods" (eso lo da el mod Mod Menu); el mod sí carga: se ve "Hello Fabric world!" en el log y la etiqueta "(Modded)".

## Estado actual
Archivos creados en `src/main/resources/`:
- `data/customized-biomes-mod/worldgen/world_preset/prototipo.json` (world preset con Overworld, Nether y End; los tres bloques son hermanos dentro de `"dimensions"`).
- `data/minecraft/tags/worldgen/world_preset/normal.json` (hace que el preset aparezca en el selector de tipo de mundo).
- `assets/customized-biomes-mod/lang/en_us.json` (clave `generator.customized-biomes-mod.prototipo` = "Prototipo").

Resultado: el preset "Prototipo" funciona con biomas nevados (`snowy_plains`, `snowy_taiga`) y `grove` mediante `minecraft:multi_noise` con franjas de temperatura/humedad. Nether y End funcionan con presets vanilla.

Lecciones aprendidas:
- Con `multi_noise` los porcentajes no son exactos (los parámetros climáticos no se distribuyen de forma uniforme, los extremos casi no aparecen). Por eso se decidió un generador propio con pesos.
- Los ids de biomas inexistentes hacen fallar la carga del mundo.
- Los mundos ya creados conservan su configuración; probar siempre con un mundo nuevo.

## Siguiente paso (en curso): generador de biomas con pesos
Hoja de ruta:
1. **`WeightedBiomeSource`** (Java, sin interfaz): biome source propio que recibe `biomes: [{biome, weight}]` y `cell_size`. Divide el mundo en celdas tipo Voronoi con punto aleatorio; cada celda elige bioma según los pesos usando una semilla derivada del mundo. "Probabilidad" = porcentaje de superficie. Limitación aceptada: el relieve lo decide el ruido del juego, no el bioma.
2. **Estructuras**: decidir cuáles aparecen (probablemente filtrando los structure sets al crear el mundo; investigar la mejor vía en 26.4). Nota: muchas estructuras dependen de los biomas presentes.
3. **Pantalla de personalización** en "Crear mundo" (botón + pantalla propia con biomas, pesos y casillas de estructuras) mediante mixins. El archivo `customized-biomes-mod.mixins.json` ya existe.

### API real de `BiomeSource` en 26.4 (verificada por el usuario)
- `protected abstract MapCodec<? extends BiomeSource> codec();`
- `protected abstract Stream<Holder<Biome>> collectPossibleBiomes();`
- `public abstract NoiseBiomeResolver createResolver(Climate.Sampler sampler);` (no recibe la semilla; se deriva muestreando el sampler en puntos fijos).
- El registro es `BuiltInRegistries.BIOME_SOURCE`. Hay que confirmar si en 26.4 es `Identifier` o `ResourceLocation` y si existe `fromNamespaceAndPath`.

### Estado a 2026-12-09 (prevalece sobre "Pendiente inmediato")
- Pasos 1, 2 y 3 hechos: `WeightedBiomeSource.java` compila, está registrado en `CustomizedBiomesMod` y `prototipo.json` lo usa. `gradlew build` termina bien.
- En 26.4 la clase es `Identifier` y existe `fromNamespaceAndPath`.
- Probado fuera del juego con el generador real: 50/30/20 y 90/5/5 salen con menos de 1 punto de desviación, cambian con la semilla y son coherentes entre chunks.
- Paso 4 hecho: el usuario lo confirmó en el juego (también con desert/taiga/grove 90/5/5).
- **Pantalla de biomas hecha** (se adelantó a las estructuras a petición del usuario). Crear mundo > Mundo > tipo Prototipo > Personalizar. Código en `src/client/java/.../client/`: `CustomizeBiomesScreen` (pantalla), `BiomePercentages` (cálculos) y `mixin/WorldCreationUiStateMixin` (activa el botón).
- Regla del usuario: los porcentajes de los biomas elegidos deben sumar exactamente 100; hay botón "Repartir por igual". Se guardan en centésimas (100 % = peso 10000) para que cuadre, p. ej., entre 3 biomas.
- `prototipo.json` solo define los valores iniciales de la pantalla. Textos en `lang/en_us.json`, `es_es.json` y `es_mx.json`; el usuario juega en inglés (`en_us`).
- Probado con un test automático de cliente (fabric-client-gametest, no guardado en el proyecto): 60/12.5/27.5 elegidos en la pantalla dieron 60.14/12.44/27.43 en el mundo creado.
- **Consulta dentro del mundo hecha** (solo informativa, no modifica nada): comando `/selected_biomes` (`SelectedBiomesCommand`, sin trucos) y botón "Selected Biomes" en el menú de pausa (`PauseScreenMixin` + `SelectedBiomesScreen`), visible solo en un jugador y en mundos con biomas personalizados. Ambos leen de `SelectedBiomes`.
- `BiomePercentages` está ahora en el paquete principal, `src/main`.
- Al redimensionar la ventana dentro de un mundo, el juego puede cerrarse con `VK_ERROR_DEVICE_LOST` (Vulkan, RTX 4060, driver 621.40). **No es del mod**: se reproduce con el mod desactivado.
- **Fronteras naturales entre biomas**: `WeightedBiomeSource` desplaza la posición con ruido antes de buscar la celda Voronoi. Se ajusta con las constantes `WARP_STRENGTH` (0 = rectas), `WARP_ROUGHNESS` y `WARP_SMALLEST_DETAIL`. Los porcentajes no cambian. Cambiar estas constantes desajusta las fronteras de los chunks nuevos en mundos ya creados.
- **Pestañas por dimensión hechas** (Overworld / Nether / End) en `CustomizeBiomesScreen`. Cada pestaña debe sumar 100; si no se marca ningún bioma, esa dimensión usa la generación normal (también el Overworld). Con alguna pestaña inválida no se puede aceptar.
  - En el End, `the_end` es fijo en los 64 chunks centrales (campo opcional `center_biome` de `WeightedBiomeSource`) y no sale en la lista; los porcentajes son de las islas exteriores.
  - `WorldDimensionsMixin` evita el aviso de "ajustes experimentales" en mundos con Nether/End personalizados.
  - `/selected_biomes` y la pantalla de pausa muestran las tres dimensiones.
- **Plantillas hechas** (2026-12-10). Botón "Templates" junto al buscador → `TemplatesScreen`. Incluidas en `BiomeTemplate.BUILT_IN` (era de hielo, salvaje oeste, amazonas, océano con islas, cuento de hadas, terror, gran bosque, cordillera, safari): solo cambian el Overworld. Las del jugador guardan las tres dimensiones en `config/customized-biomes-mod/templates.json` (`TemplateStorage`; en desarrollo, dentro de `run/`).
- **Mundo de islas** (casilla en la pestaña Overworld, campo opcional `islands` de `WeightedBiomeSource`): único caso en que los biomas cambian el relieve. `IslandTerrain` sustituye la función `overworld/continents` a través de `RandomStateMixin`; no se guarda en el mundo, se recalcula. Océanos (`#is_ocean`) van en el mar, playas (`#is_beach`) en la costa y el resto en tierra. La superficie de tierra se calibra para cumplir los porcentajes. Requiere al menos un bioma de océano.
  - Medido: océanos 99 % bajo el agua; biomas de tierra ~83 % fuera (el resto son ríos y canales del juego). Aparición en tierra en 39 de 40 semillas.
- **Biomas de cueva aparte** (`#is_cave`; campo opcional `caves` de `WeightedBiomeSource`): solo aparecen bajo tierra (profundidad ≥ 0.1, como el juego normal) y **no cuentan en el 100 %** de la superficie. Su porcentaje es la parte del mapa que los tiene debajo; suman 100 como máximo y pueden sumar menos. Los mundos creados antes, con cuevas dentro de `biomes`, no cambian. La plantilla "Ice Age" lleva `ice_caves` al 50 %.
- El ruido compartido está en `SmoothNoise`. Cambiarlo altera los mundos existentes.
- **Estructuras hechas** (2026-12-11). En cada pestaña, el botón "Structures"/"Biomes" cambia la lista. Cada estructura tiene casilla y deslizador 0-10 (5 = normal; cada nivel dobla o reduce a la mitad la cantidad; tope de 1 cada 25 chunks en los niveles altos).
  - Lógica en `StructureLevels`. Se guarda por dimensión en el generador (campo opcional `customized-biomes-mod:structures`, `NoiseBasedChunkGeneratorMixin`), solo los niveles distintos de 5. `ChunkGeneratorMixin` cambia las distancias en `createState`; sin cambios, no toca nada. Funciona también con biomas normales.
  - Se ajustan por conjunto (todas las aldeas juntas); fortaleza del Nether y bastión comparten conjunto, pero se separan por tipo.
  - Aviso (texto rojo y confirmación al pulsar Done) si faltan strongholds (portal) o fortalezas del Nether (blazes, ojos de ender): sin ellas no se llega al End.
  - Botón "Random": nivel al azar 0-10 para las estructuras de la pestaña visible. No toca las strongholds (decisión del usuario); las fortalezas del Nether salen de 1 a 10.
  - En gris y al final, las que no admiten ninguno de los biomas elegidos. Las plantillas del jugador guardan las estructuras; las incluidas no las tocan.
  - Los puestos de saqueadores dejan de evitar las aldeas si se cambia la frecuencia de cualquiera de los dos.
  - Medido: proporciones exactas por nivel. Con todo a 10, generar el Overworld tarda unas 3 veces más.
  - No son estructuras para el juego (no salen en la lista): mazmorras con spawner, pozos del desierto, geodas, fósiles del Overworld.
- **Botín de los cofres hecho** (2026-12-11). Segundo deslizador por estructura, de 1 a 5 (×¼, ×½, normal, ×2, ×3 de media). Lógica en `StructureLoot`; `LootTableMixin` actúa al llenarse el cofre (la primera vez que se abre) y mira en qué estructura está. Campo opcional `customized-biomes-mod:loot` del generador. Incluye barriles y vagonetas con cofre; no cambia trampas, vasijas, mazmorras ni las cajas fuertes (vaults) de las cámaras de desafío.
  - Sin cofres: cabañas de bruja, monumentos oceánicos, ruinas de sendero y fósiles del Nether.
  - "Random" también cambia el botín, salvo el de las strongholds. "Check all" devuelve frecuencia y botín a lo normal. Las plantillas del jugador lo guardan.
- **Mobs hechos** (2026-12-11). Tercer botón de vista ("Biomes" / "Structures" / "Mobs") en cada pestaña. Cada mob, con casilla y deslizador de 0 a 1000 % de lo normal (paradas de 10 en 10 hasta 100, luego 125...1000). Aviso amarillo si alguno pasa de 100 %. Secciones: monstruos, animales y amistosos, acuáticos; en gris los que no salen con los biomas/estructuras elegidos (`NaturalMobs`).
  - Lógica en `MobRates`; campo opcional `customized-biomes-mod:mobs` del generador. Cambia la probabilidad de elegir cada mob, el número de intentos (hasta ×10) y el cupo: un mob al 400 % ocupa 1/4 de plaza (según su UUID) y los que bajan de 100 % reducen el cupo. Mixins: `NaturalSpawnerMixin`, `SpawnStateMixin`, accesores del cupo, `ServerLevelMixin` (fantasmas, patrullas, gatos, vendedor ambulante: su reloj va más rápido o lento), `CatSpawnerMixin`, `VillageSiegeMixin` (20 zombis × %). También los animales que nacen con el terreno.
  - No cambia: generadores (spawners), huevos, cría, mobs con los que se crea una estructura (aldeanos, guardianes mayores, shulkers, piglins de bastión...).
  - Aldeanos y gólems de hierro (2026-12-11): los que trae la aldea al generarse se quitan o se copian (`StructureTemplateMixin`); los gólems que invocan los aldeanos: por debajo de 100 % se invocan menos (`VillagerMixin`), por encima los aldeanos toleran tantos gólems como el porcentaje/100 (`GolemSensorMixin`). La cría no cambia. Probado: aldeas con 0 % sin aldeanos ni gólems; con 300 %, 24 aldeanos y 3 gólems frente a 8-12 y 1.
  - Máximo 10000 % (experimental, aviso rojo por encima de 1000 %, `MobRates.SAFE_MAX`). Los intentos de aparición por chunk se limitan a 10 (`MAX_ATTEMPTS`): por encima de 1000 % sube el tope de mobs, no la velocidad a la que aparecen.
  - Sin "Random" para mobs (no pedido). Plantillas del jugador y Selected Biomes / `/selected_biomes` incluyen los mobs.
  - Probado: interfaz, guardado en el mundo y plantillas. Fase con zombi 1000 %, creeper 0 %, esqueleto 10 %: ~250-300 zombis, 0 creepers, esqueletos muy reducidos. No se midió la fase normal de comparación ni los animales al generar terreno (la ventana de prueba se cerró dos veces al empezar la segunda fase).
- **Valores iniciales** (2026-12-11, pedido del usuario): `prototipo.json` marca todos los biomas vanilla del Overworld: los 52 de superficie a partes iguales (1.92-1.93 %, suman 100) y las 5 cuevas al 10 % cada una. Nether y End siguen sin marcar (generación normal). Los biomas de otros mods no salen marcados (la lista del JSON es fija).
- **Candados** (2026-12-11): cada bioma de superficie marcado tiene un candado (`LockIconButton`, el de la dificultad). "Repartir por igual" no toca los bloqueados y reparte entre los demás lo que falte para 100. Las cuevas no llevan candado (ese botón no las cambia). Los candados no se guardan: al cargar una plantilla que cambia una pestaña con candados se pide confirmación (`TemplatesScreen`) y se pierden. Probado en el juego.
- **Servidores** (2026-12-11, probado): el servidor necesita el mod (y Fabric API); los jugadores no. Un cliente vanilla 26.4 sin Fabric entró a un servidor con un mundo personalizado (Fabric no sincroniza `biome_source` con los clientes). Para personalizar: crear el mundo en un jugador y copiar la carpeta al servidor (los ajustes van en el mundo; cambiarlos con el servidor en marcha no se guarda). `level-type=customized-biomes-mod\:prototipo` en `server.properties` también funciona, con los valores iniciales. En 26.4 el servidor trae `white-list=true` por defecto.
  - Textos que envía el servidor (`/selected_biomes`, nombres de estructuras y niveles): `ModText.tr` les pone el inglés de `en_us.json` como respaldo; sin mod se ven en inglés en vez de la clave.
- **Idiomas** (2026-12-11): en_us, es_es, es_mx, de_de, fr_fr, fr_ca, it_it, pt_br, pt_pt, sv_se, da_dk, nb_no, ru_ru, ja_jp, ko_kr. Si falta una clave, el juego usa el inglés. Al añadir textos nuevos, añadirlos en todos (o quedarán en inglés).
- **Nombre visible del tipo de mundo: "Custom +"** (2026-12-11, elegido por el usuario; igual en todos los idiomas). El id interno sigue siendo `prototipo` (no cambiarlo: lo usan los mundos creados y `level-type` de los servidores).
- **README** (2026-12-11): `README.md` (inglés) y `README.es.md`. Icono nuevo en `assets/.../icon.png` (128 px) y `publish/icon-512.png` para las webs; se generan con `publish/make_icon.py`. Descripción de `fabric.mod.json` actualizada; autor: orlancssst; enlaces: GitHub https://github.com/orlancst/customized-biomes-mod (usuario de GitHub orlancst, correcto) en `contact`; Discord https://discord.gg/8M2GrHqkJT en los README. Ko-fi https://ko-fi.com/orlancssst en los README y `.github/FUNDING.yml`. Licencia MIT (elegida por el usuario). Versión `1.0.0-beta.1` (el usuario la considera beta; README y descripción lo indican).
- **Biomas del Overworld en secciones** (Surface / Oceans / Underground), con los marcados al principio de cada una. En la pantalla de elegir, las cuevas ya no llevan "(underground)" en el nombre (lo dice el título); en Selected Biomes y `/selected_biomes` sí, porque ahí no hay secciones.
- **Ideas pendientes:** estructuras propias para las plantillas incluidas; casilla de mundo montañoso; "Random" para mobs.
- Ojo con el autocompletado de imports en IntelliJ: había añadido `org.joml.Math` y `DoubleBlockCombiner`, que rompían la compilación.

### Pendiente inmediato
El usuario aún no había pegado ni compilado este código. Estaba preguntando dónde crear el archivo y dónde está la clase principal. Lo que falta:
1. Crear `WeightedBiomeSource.java` en `src/main/java/<paquete del mod>/` (mismo paquete que la clase principal). Borrador (puede necesitar ajustes de imports/API):

```java
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.List;
import java.util.stream.Stream;

public class WeightedBiomeSource extends BiomeSource {

    public record Entry(Holder<Biome> biome, int weight) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Biome.CODEC.fieldOf("biome").forGetter(Entry::biome),
                Codec.intRange(0, 10000).fieldOf("weight").forGetter(Entry::weight)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<WeightedBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Entry.CODEC.listOf().fieldOf("biomes").forGetter(s -> s.entries),
            Codec.intRange(16, 4096).optionalFieldOf("cell_size", 256).forGetter(s -> s.cellSize)
    ).apply(i, WeightedBiomeSource::new));

    private record CachedSeed(Climate.Sampler sampler, long seed) {}

    private final List<Entry> entries;
    private final int cellSize;      // en bloques
    private final int cellQuarts;    // en unidades de bioma (4 bloques)
    private final int totalWeight;
    private volatile CachedSeed cached;

    public WeightedBiomeSource(List<Entry> entries, int cellSize) {
        this.entries = List.copyOf(entries);
        this.cellSize = cellSize;
        this.cellQuarts = Math.max(1, cellSize >> 2);
        int total = 0;
        for (Entry e : this.entries) total += e.weight();
        if (total <= 0) throw new IllegalArgumentException("Al menos un bioma debe tener peso mayor que 0");
        this.totalWeight = total;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return entries.stream().filter(e -> e.weight() > 0).map(Entry::biome);
    }

    @Override
    public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
        long seed = seedFor(sampler);
        return (x, y, z) -> pick(seed, x, z);
    }

    private long seedFor(Climate.Sampler sampler) {
        CachedSeed c = cached;
        if (c != null && c.sampler() == sampler) return c.seed();
        long h = 0x9E3779B97F4A7C15L;
        for (int i = 1; i <= 4; i++) {
            Climate.TargetPoint p = sampler.sample(i * 1013, 0, i * 877);
            h = mix(h ^ p.temperature());
            h = mix(h ^ p.humidity());
            h = mix(h ^ p.continentalness());
            h = mix(h ^ p.erosion());
            h = mix(h ^ p.weirdness());
        }
        cached = new CachedSeed(sampler, h);
        return h;
    }

    // Celdas con punto aleatorio (Voronoi): cada celda elige su bioma según los pesos.
    private Holder<Biome> pick(long seed, int qx, int qz) {
        int s = cellQuarts;
        int cx = Math.floorDiv(qx, s);
        int cz = Math.floorDiv(qz, s);
        double best = Double.MAX_VALUE;
        int bestX = cx, bestZ = cz;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = cx + dx, nz = cz + dz;
                long h = hash(seed, nx, nz, 0);
                double px = nx * (double) s + unit(h) * s;
                double pz = nz * (double) s + unit(mix(h)) * s;
                double d = (qx - px) * (qx - px) + (qz - pz) * (qz - pz);
                if (d < best) { best = d; bestX = nx; bestZ = nz; }
            }
        }
        double r = unit(hash(seed, bestX, bestZ, 1)) * totalWeight;
        Holder<Biome> last = null;
        for (Entry e : entries) {
            if (e.weight() <= 0) continue;
            last = e.biome();
            r -= e.weight();
            if (r < 0) return e.biome();
        }
        return last;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static long hash(long seed, int x, int z, int salt) {
        return mix(seed ^ mix(x * 0x9E3779B97F4A7C15L + mix(z + salt * 0xC2B2AE3D27D4EB4FL)));
    }

    private static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }
}
```

2. Registrarlo en `onInitialize()` de la clase principal (el nombre del método del identificador puede variar en 26.4):

```java
Registry.register(
        BuiltInRegistries.BIOME_SOURCE,
        Identifier.fromNamespaceAndPath("customized-biomes-mod", "weighted"),
        WeightedBiomeSource.CODEC
);
```

3. Cambiar en `prototipo.json` el bloque `"minecraft:overworld"` para que use el nuevo tipo (dejar Nether y End como están):

```json
"biome_source": {
  "type": "customized-biomes-mod:weighted",
  "cell_size": 256,
  "biomes": [
    { "biome": "minecraft:snowy_plains", "weight": 50 },
    { "biome": "minecraft:snowy_taiga", "weight": 30 },
    { "biome": "minecraft:grove", "weight": 20 }
  ]
}
```

4. Probar en un mundo nuevo con el tipo "Prototipo" (F3 muestra el bioma); validar con casos extremos de pesos (90/5/5) y revisar errores de compilación y de carga.

## Cómo trabajar con esta persona
- Pedir los errores de consola/compilación completos cuando algo falle.
- Cuando algo dependa de la API de 26.4, comprobar la clase real antes de escribir código.
- Mantener los pasos pequeños y verificables: una etapa, una prueba en el juego, y seguir.
