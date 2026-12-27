# Frames Map 3D

Renders Minecraft maps in three dimensions inside item frames.

## Features

- Item-framed maps render the surrounding terrain in 3D based on the map's saved data
- Client-side settings screen to tune level-of-detail / rendering aggressiveness
- Translated into 12 languages: English, Spanish (Spain and Mexico), Portuguese (Brazil), French, German, Italian, Russian, Polish, Japanese, Korean, Simplified Chinese and Traditional Chinese

## Requirements

- Minecraft 26.1.2
- Fabric Loader 0.19.5+
- Fabric API

## Installation

1. Download the JAR
2. Place it in your `mods` folder
3. Launch the game

### Multiplayer is client-optional

The mod runs on both sides, but **only needs to be installed where you want the 3D effect**:

- Install it on the **server** so it can capture the terrain around framed maps.
- Install it on a **client** to actually see the 3D relief. Clients without it can still join a
  server that has the mod and will simply see the flat vanilla map — no connection error, and
  item-frame right-click keeps its normal behavior.
- Likewise, a client with the mod can join a server without it; it just won't receive 3D data.

## Attribution

This mod is a fork/port of [3D Maps](https://www.curseforge.com/minecraft/mc-mods/d-maps)
by [rainbowtwister7777](https://www.curseforge.com/members/rainbowtwister7777/projects), porting it
from Fabric to Fabric 26.1.2.

## License

Frames Map 3D is licensed under the **MIT License**. The original mod has its own terms, set by its author. See
[`LICENSE`](LICENSE) for the full text and [`NOTICE`](NOTICE) for attribution details.
