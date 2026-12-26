# PokeGarden design overview

The first playable milestone is **one shared garden and one Caterpie**.
The player builds a habitat, attracts a visitor, feeds it, and gives it a
place to live. These are the agreed rules for future implementation.

## From the garden edge to a permanent home

The lifecycle is **Absent → Appearing → Visitor → Resident**. Later, a
resident will also be able to go through **Evolving → Resident**.

| State | What the player sees | What must happen next |
| --- | --- | --- |
| Absent | No managed Caterpie is present. | Reach Garden Rank 1 or higher, with at least 6 meadow tiles and at least 1 leafy tree. All three conditions must hold. |
| Appearing | Caterpie appears at the garden edge. | Keep all appearance conditions true, provide at least 1 reachable Leaf Cluster lure, and leave a valid entry path into the garden. |
| Visitor | Caterpie enters the garden. | This Caterpie must eat 3 Leaf Clusters during the current visit and claim a Sheltered Branch. |
| Resident | Caterpie belongs to the garden. | Keep that association across saves and server restarts without duplicating Caterpie or resetting its progress. |

Without eligible habitat, PokeGarden makes no managed appearance. Ordinary
wild Cobblemon spawns continue as usual. Every blocked condition must have
an explanation. For example, if the player has four meadow tiles and no
leafy tree, show both “4 of 6 meadow tiles” and “Needs 1 leafy tree.”

### What counts as a meal

Count a successful consumption event only when the eater is the tracked
visitor and the event belongs to its current visit. Placing an item or
clicking it earns no credit. Each event has an ID so the server can ignore
a second delivery of the same event.

For example, Caterpie eats one cluster and the server receives the same
event twice. Progress is still **1 of 3**. Another Pokémon eats a cluster.
Progress stays at **1 of 3**. Caterpie must eat two more during this visit
and claim a Sheltered Branch to become a resident. A new visit starts its
own meal count.

## Minecraft definitions approved December 26, 2026

| Term | Rule |
| --- | --- |
| Garden | Use `/pokegarden define` to set the shared garden with a 16-block radius. |
| Garden Rank | Start at 1. The debug command `/pokegarden rank <n>` sets the rank to the number supplied. |
| Meadow tile | A block in the datapack tag `#pokegarden:meadow`, such as a grass block or moss block. A tag groups blocks so the rules can refer to the whole group by name. |
| Leafy tree | A log in `#minecraft:logs` adjacent to a block in `#minecraft:leaves`. |
| Leaf Cluster | The custom lure item `pokegarden:leaf_cluster`. Players can craft it from leaves or obtain it with `/give`. |
| Sheltered Branch | A log block with leaves directly above it. The visitor must claim it for residency. |
| Poké Balls | Players cannot catch managed PokeGarden visitors or residents. Ordinary wild Pokémon keep their usual capture behavior. |

## How the rules fit together

Each species has a data file keyed by an ID such as `species:caterpie`.
The part before the colon is the namespace. It tells the game which group
the name belongs to. The same Java code evaluates every species.

A requirement tree combines small checks called leaves. Each leaf has a
type that tells the evaluator what to check. An `all` group passes when
every child passes, `any` needs at least one, and `not` reverses one check.
For example, the appearance rule is an `all` group with three leaves.

| Leaf type | Question for Caterpie |
| --- | --- |
| `garden_rank` | Is the rank at least 1? |
| `terrain_tile_count` | Are there at least 6 meadow tiles? |
| `plant_count` | Is there at least 1 leafy tree? |
| `loose_item_count` | Is at least 1 Leaf Cluster lure reachable? |
| `path_exists` | Is there a valid entry path? |
| `item_consumed_count` | Has this visitor eaten at least 3 Leaf Clusters in `current_visit`? |
| `structure_claimed` | Has this visitor claimed a Sheltered Branch? |

The server supplies the facts. The pure `RequirementEvaluator` reads them
and returns a `RequirementResult`. For four meadow tiles, `passed` is false,
`current` is 4, `target` is 6, and `reason` explains that two more tiles
are needed. Checking again changes nothing. The `LifecycleCoordinator`
decides when to change state using the results.

## Saving a resident

The server keeps the official record of each managed Pokémon in the
world's persistent data using Minecraft's `SavedData`. The in-world entity
is a live view of that record. When the world loads, the server uses the
existing record to identify the resident and its garden. Loading the world
must never create a second resident or start the lifecycle over.

## Proposed layout

| Location | Responsibility |
| --- | --- |
| `garden/` | `GardenManager` manages the garden, `GardenState` holds its facts, and `GardenScanner` examines blocks inside the bounds. |
| `ecology/` | `SpeciesRuleLoader` reads rule files and `RequirementEvaluator` checks them against the facts. |
| `pokemon/` | `LifecycleCoordinator` handles transitions. This package tracks visitors and residents. |
| `integration/CobblemonAdapter` | The only place that calls Cobblemon. It translates between Cobblemon and PokeGarden. |
| `resources/data/pokegarden/ecology/caterpie.json` | Caterpie's rules as data. No species-specific Java script is needed. |

## Cobblemon 1.8.4 integration notes

**Unverified source observations.** Before using any of these, inspect the
compiled Fabric dependency with `javap` as described in the
[coding agent guide](../../AGENTS.md#verify-apis-before-writing-code).
Record the exact Java signatures in the phase that uses them.

- The observed `CobblemonEvents` fields carried `@JvmField`, which would
  let Java read an event directly as `CobblemonEvents.X`.
- Check `POKEMON_CAPTURED`, `POKE_BALL_CAPTURE_CALCULATED`,
  `POKEMON_ENTITY_SAVE_TO_WORLD` (seen as cancelable), and `ENTITY_SPAWN`.
  Verify when each fires and what it can prevent.
- Check `Pokemon.sendOut(ServerLevel, Vec3, ...)` and
  `PokemonProperties.createEntity(Level, ServerPlayer)`. The dots stand
  for parameters that still need checking.
- Check how Java accesses `Pokemon.persistentData`, seen in source as a
  `CompoundTag` (a collection of named values).

## Phase 0 walkthrough

This first commit adds four text files. There is no Java code to run yet
and no API signature has been verified in this phase.

1. [README.md](../../README.md) introduces the game, pins the versions that
   must work together, and lists the commands to use once the build exists.
2. [AGENTS.md](../../AGENTS.md) tells coding agents how to check APIs, keep
   changes small, and explain each phase for the owner to review.
3. [docs/design/overview.md](overview.md) is this file. It connects the
   player's actions to the checks and state changes the server will make.
4. [.gitignore](../../.gitignore) tells Git to skip local build caches,
   compiled output, test worlds, and editor settings so they stay out of
   commits.
