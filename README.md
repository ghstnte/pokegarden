# PokeGarden

PokeGarden is a Fabric sidemod for Cobblemon. The goal is a living garden
in the style of Viva Piñata. What you build determines which wild Pokémon
appear at the edge of your garden, come in for a visit, and decide to stay.

The first playable goal is one garden and one Caterpie. Grow a leafy tree,
leave out Leaf Clusters, and give your visitor a Sheltered Branch to claim.

**Phase 4** runs the first visit on the server. Stand on flat ground and use
`/pokegarden define`. Give the garden six grass or moss tiles and a log
with leaves touching its side. Drop Leaf Clusters with Q on clear ground
connected to the edge. After three meals and a claim on a log with leaves
directly above it, the visitor settles down as a resident.

Use `/pokegarden inspect` for the habitat summary or `/pokegarden inspect caterpie`
and `/pokegarden debug` for live progress and blocked conditions. Defining a
garden and setting `/pokegarden rank <n>` require permission level 2.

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
- [Phase 4 walkthrough](docs/phase-4-walkthrough.md) follows a visit from the first appearance through a world reload.
- [Desktop checklist](docs/first-playable-test-checklist.md) builds a test garden one step at a time.
- [Coding agent guide](AGENTS.md) explains how to make changes and verify game APIs.
