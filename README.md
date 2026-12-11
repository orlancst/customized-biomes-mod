<p align="center"><img src="publish/icon-512.png" width="128" alt="Customized Biomes Mod icon"></p>

# Customized Biomes Mod

*[Leer en español](README.es.md)*

> **Beta (1.0.0-beta.1).** The mod works, but some parts haven't been fully tested yet and there may be bugs. Fixes and new features are coming soon. Please report any problem you find, and back up your worlds.

A Fabric mod for **Minecraft Java 26.4** that adds a new world type, **"Custom +"**. When you create a world you decide:

- **Biomes** – which biomes appear and **what percentage of the world** each one covers.
- **Structures** – how often each structure appears (villages, temples, strongholds, bastions…).
- **Chest loot** – how much loot the chests of each structure contain.
- **Mobs** – how often each mob spawns naturally, from 0 % (never) to 1000 % (and up to 10000 % as an experimental option).

Everything can be set separately for the **Overworld**, the **Nether** and the **End**.

## Features

### Biomes
- Pick any biome and give it an exact percentage; the selected biomes of each dimension must add up to 100 %.
- **Split equally** divides the 100 % between the selected biomes. A **lock** keeps a biome's percentage untouched when splitting.
- **Cave biomes** (Lush Caves, Dripstone Caves, Deep Dark…) are set apart: they only appear underground and don't count towards the 100 %.
- **Island world**: an ocean world with scattered islands. Ocean biomes go in the sea, beaches on the coast and everything else on the islands.
- Biome borders are irregular and natural-looking, not straight lines.
- If you don't select any biome in a dimension, that dimension generates normally.

### Structures and loot
- Each structure has a frequency slider from **0 (never) to 10 (everywhere)**; 5 is the normal amount, and each step doubles or halves it.
- Chests have a loot slider from **1 (scarce) to 5 (abundant)**; 3 is normal.
- A **Random** button gives every structure a random frequency and loot level.
- Structures that can't appear with your chosen biomes are shown in grey.
- You get a warning if your settings make the End unreachable (no strongholds, or no Nether fortresses for Eyes of Ender).

### Mobs
- One slider per mob: 0 %, 10 %, 20 % … 100 % (normal) … 1000 %. Values above 1000 % are experimental and marked in red.
- Includes the special spawns: phantoms, patrols, cats, the wandering trader, zombie sieges, and the villagers and iron golems that come with villages.
- Mobs that can't appear with your chosen biomes or structures are shown in grey.
- Spawners, spawn eggs and breeding are not changed.

### Templates
- 9 built-in templates: Ice Age, Wild West, Amazon, Ocean with Islands, Fairy Tale, Horror, Great Forest, Mountain Range and Safari.
- Save your own templates (biomes, structures, loot and mobs of the three dimensions) and reuse them in other worlds.

### Inside the world
- **Selected Biomes** button in the pause menu (singleplayer) and the **`/selected_biomes`** command show the settings of the current world.

## How to use it

1. **Singleplayer** → **Create New World** → **World** tab.
2. Set **World Type** to **Custom +** and press **Customize**.
3. Use the **Overworld / Nether / End** tabs and, in each one, the **Biomes / Structures / Mobs** buttons. **Templates** opens the template list.
4. Press **Done** and create the world.

> Settings are saved inside the world when it is created and can't be changed afterwards. Existing worlds are not affected.

## Installation

### Requirements
- Minecraft Java Edition **26.4**
- [Fabric Loader](https://fabricmc.net/use/) **0.20.1** or newer
- [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4
- Java 25 (included with the official Minecraft Launcher)

### Singleplayer
1. Install Fabric Loader for 26.4 with the [Fabric installer](https://fabricmc.net/use/installer/).
2. Put `customized-biomes-mod-1.0.0-beta.1.jar` and the Fabric API `.jar` in your `.minecraft/mods` folder.
3. Start the game with the **Fabric** profile.

### Servers
- **Only the server needs the mod** (plus Fabric API). Players can join with a normal, unmodded Minecraft 26.4.
- To use custom settings, create the world in singleplayer with the mod, then copy the world folder to the server (as the `world` folder, or the name in `level-name`).
- Alternatively, `level-type=customized-biomes-mod\:prototipo` in `server.properties` creates a "Custom +" world with the default settings.
- Note: in 26.4 new servers have `white-list=true` by default.

## Community and bug reports

- Report bugs and suggestions: [GitHub Issues](https://github.com/orlancst/customized-biomes-mod/issues)
- Discord server: https://discord.gg/8M2GrHqkJT

## Support

If you enjoy the mod and want to support my projects, you can buy me a coffee on [Ko-fi](https://ko-fi.com/orlancssst). Thank you!

## Languages

English, Spanish (Spain and Mexico), German, French (France and Canada), Italian, Portuguese (Brazil and Portugal), Swedish, Danish, Norwegian, Russian, Japanese and Korean.

Any missing text falls back to English. Messages sent by a server to players without the mod are shown in English.

## Known limitations

- The terrain shape (mountains, valleys) comes from the normal world generator; biomes don't change it, except in the island world.
- Biomes added by other mods should appear in the list if that mod tags them as Overworld, Nether or End biomes (not tested yet). They are never selected by default.
- High mob percentages can slow the game down, especially above 1000 %.

## Building from source

```
gradlew build
```

The mod `.jar` is created in `build/libs/`.

## License

[MIT](LICENSE).
