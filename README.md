# PokeGarden

PokeGarden is a Fabric sidemod for Cobblemon. The goal is a living garden
in the style of Viva Piñata. What you build determines which wild Pokémon
appear at the edge of your garden, come in for a visit, and decide to stay.

The first playable goal is one garden and one Caterpie. Grow a leafy tree,
leave out Leaf Clusters, and give your visitor a Sheltered Branch to claim.

**Phase 3** checks Caterpie’s rules in the shared garden. Use `/pokegarden define` to
place it, `/pokegarden inspect` to scan the habitat and `/pokegarden rank <n>`
to set its rank. Defining a garden and changing rank require permission level 2.

Run `/pokegarden inspect caterpie` to see each requirement and its progress.
Lures, paths, meals and claims show as unknown until the server can measure
them. Managed Pokémon visits are still planned.

## Locked stack

| Part | Version or choice |
| --- | --- |
| Java | JDK 21 |
| Minecraft | 1.21.1 |
| Fabric Loader | 0.17.2+ |
| Fabric API | 0.116.6+1.21.1 |
| Mappings | Mojang official mappings |
| Cobblemon | 1.8.4F for Fabric |

Mappings give Minecraft classes and methods readable names. Use those names
when reading the code and checking method signatures.

Gradle fetches Cobblemon from [the Cobblemon releases repository](https://artefacts.cobblemon.com/releases)
using this dependency declaration.

```gradle
modImplementation("com.cobblemon:fabric:1.8.4+1.21.1")
```

## Build and run

Use JDK 21 and run these commands from the project folder.
The wrapper (`./gradlew`) runs the Gradle version selected by the project.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Compile the mod, run checks, and package the mod into a JAR file. |
| `./gradlew test` | Run the automated tests. |
| `./gradlew runClient` | Launch Minecraft with the mod for local testing. |

## Docs

- [Design overview](docs/design/overview.md) covers the garden rules, Caterpie's visit, and how the game will remember residents.
- [Phase 0 walkthrough](docs/design/overview.md#phase-0-walkthrough) explains the four files in this first commit.
- [Phase 1 walkthrough](docs/phase-1-walkthrough.md) follows a capture from the Fabric entrypoint to the log and explains the build.
- [Phase 2 walkthrough](docs/phase-2-walkthrough.md) shows how to place, scan and save the shared garden.
- [Phase 3 walkthrough](docs/phase-3-walkthrough.md) follows a JSON rule from a server datapack to the inspection report.
- [Coding agent guide](AGENTS.md) explains how to make changes and verify game APIs.
