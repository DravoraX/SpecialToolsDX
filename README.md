# SpecialToolsDX 1.0.0

**Author** DrvaoraX  ·  **Licensed to** DravoraX

## First run

1. Stop the server. Put only `SpecialToolsDX-1.0.0.jar` in `plugins/` and start the server.
2. As an operator, run `/stdx menu`. Click a tool to give it to yourself, or click the chest in its row to claim all three. Leave three inventory slots free for a kit.
3. Switch to Survival. Break the middle of a stone wall with the pickaxe, dig straight down into a dirt patch with the shovel, or cut the lowest log of a tree. Hold sneak to break just one block.

Use a server's supported Java runtime. The plugin targets Java 21 bytecode. Paper's [version table](https://docs.papermc.io/paper/getting-started/) lists Java 21 for 1.21.11 and Java 25 for 26.1 and later.

## Tools

Each tool comes in iron, diamond and netherite. Defaults are Efficiency V, Unbreaking III and Mending I.

| Tool | Ability | Limits |
| --- | --- | --- |
| Rift Pickaxe | Clears up to nine pickaxe blocks in the plane of the face you hit. | Checks tool suitability and skips diamond-tier blocks when using iron. |
| Dune Shovel | Clears up to nine shovel blocks in the same plane. | Skips stone and other materials outside the shovel tag. |
| Canopy Axe | Follows matching, unstripped logs upwards and sideways, including diagonal branches. | Start at the bottom. Requires a rise of at least two blocks and three nearby, matching, nonpersistent leaves with distance 1. |

The tree check is a heuristic. Touching logs of the same species can connect trees and builds. Sneak near wooden structures. Logs below the starting block stay in place. A scan that reaches an unavailable chunk, exceeds the log limit, extends more than seven blocks along X or Z, or rises over 48 blocks stops at the original cut.

## Commands

`/specialtoolsdx`, `/specialtools` and `/stdx` are equivalent.

| Command | Purpose |
| --- | --- |
| `/stdx inspect` | Show the held tool, expiry and current mode. |
| `/stdx mode single` | Disable area mining and tree felling until changed or disconnected. |
| `/stdx mode area` | Restore special abilities. Sneak still works. |
| `/stdx menu` | Open the operator workshop. |
| `/stdx give Alex kit diamond` | Give three permanent tools with the shipped defaults. |
| `/stdx give Alex pickaxe netherite 7d` | Give a pickaxe with seven days of special power. |
| `/stdx give Alex axe iron 30m` | Give an iron axe with 30 minutes of special power. |
| `/stdx reload` | Validate and apply config changes. Invalid settings keep the last good configuration. |

Give syntax is `/stdx give <online-player> <pickaxe|axe|shovel|kit> [iron|diamond|netherite] [duration]`. Console commands omit the slash. Durations accept `permanent` or a positive whole number followed by `s`, `m`, `h` or `d`, up to 365 days and six digits. The timer starts at issue and runs while offline. The absolute deadline appears in UTC. Expiry removes the ability only. The item and enchantments remain.

| Permission | Default |
| --- | --- |
| `specialtoolsdx.use` | Everyone |
| `specialtoolsdx.give` | Operators, including menu access |
| `specialtoolsdx.reload` | Operators |

## Administration

Edit `plugins/SpecialToolsDX/config.yml` and run `/stdx reload`. Set disabled worlds by exact name. Exclusions affect the special ability, including which blocks can start it. The server still controls the player's original block break. Name, enchantment and duration changes apply to newly issued tools. Powers are identified by persistent item data and material. Renaming vanilla gear cannot grant a power. Changing the material of an issued item, such as by smithing, invalidates its original tier.

The default limit is eight extra targets per tick per player and 128 logs per tree. A player can have one pending job. Each extra break uses the server's player break operation, so protection listeners can veto individual breaks and the server handles loot, experience and wear. Block entities are excluded. The last durability point is reserved on extra breaks only. Changes to the held tool, mode, player world or settings can interrupt work. On regionized servers, player tasks use the entity scheduler and skip blocks outside the current region. No chunks are requested for loading.

## Build and verification

With JDK 21 or newer and Maven 3.9, run `mvn clean package` from the source folder. The JAR appears in `target/`. The Spigot API is provided by the server. No separate library plugin or license service is required. The proprietary license notice is in `src/main/resources/LICENSE.txt` and inside the JAR.

See [TESTING.md](TESTING.md) for the checked versions, simulation limits and staging checklist.
