# MineRegen

A Fabric mod for Minecraft 26.4.1 that regrows ores after players mine them.

## Requirements

- Minecraft 26.4.1
- Fabric Loader 0.20.1 or newer
- Fabric API
- Java 25

## Installation

Put `mineregen-1.0.0.jar` in the `mods/` folder, together with Fabric API. The mod runs server-side, so players don't need it to join a dedicated server. It also works in singleplayer.

## How it works

A naturally generated ore mined by a player in survival or adventure mode comes back in the same spot after a delay. Deepslate ores come back as deepslate.

These do **not** respawn:

- Ores mined in creative mode
- Ores placed during play, whether by a player, a piston or a command such as `/setblock` or `/fill`
- Ores destroyed by something other than a player, such as an explosion

When an ore is due:

- If a block, player or mob occupies the spot, the ore waits until it is clear. Replaceable blocks such as water, lava and short grass are overwritten.
- If the area isn't loaded, the ore waits until it is.

Timers count game time, so they pause while the server is off. Pending respawns are saved with the world.

> **Note:** ores placed *before* the mod was installed can't be told apart from natural ones, so they will respawn when mined.

## Configuration

`config/mineregen.json` is created on first start. After editing it, run `/mineregen reload` or restart the server.

| Ore            | Default delay |
|----------------|---------------|
| Coal           | 5 min         |
| Copper         | 7 min         |
| Iron           | 10 min        |
| Gold           | 15 min        |
| Redstone       | 15 min        |
| Lapis          | 15 min        |
| Diamond        | 20 min        |
| Emerald        | 25 min        |
| Nether Quartz  | 7 min         |
| Ancient Debris | 30 min        |

Each entry has a delay in `minutes` and the list of `blocks` it applies to:

```json
{
  "ores": {
    "coal": {
      "minutes": 5,
      "blocks": ["minecraft:coal_ore", "minecraft:deepslate_coal_ore"]
    },
    "diamond": {
      "minutes": 0,
      "blocks": ["minecraft:diamond_ore", "minecraft:deepslate_diamond_ore"]
    }
  }
}
```

- Set `minutes` to `0` to stop an ore from respawning. Decimals such as `0.5` are allowed.
- Add entries or block IDs to cover modded ores.
- Only the ores listed in the file respawn. The example above is shortened, so using it as-is would turn off all the others.
- If the file can't be read at server start, the defaults are used and the error is logged.

## Commands

`/mineregen` lists each configured ore with its delay and block IDs. Any player can run it, as can the server console.

It shows the configuration currently in use, so later edits to the file appear after a reload or restart.

`/mineregen reload` reloads `config/mineregen.json`. It can be run from the server console or by players with operator permission level 2 or higher.

- If the file can't be read, the current configuration stays in use and the error is logged.
- Ores already waiting to respawn keep their original time, even if their delay changed or was set to `0`.

## Building

With JDK 25:

```sh
./gradlew build
```

The jar is written to `build/libs/`.

## License

[MIT](LICENSE)
