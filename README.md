# PokeGarden

PokeGarden is a planned Fabric sidemod for Cobblemon. It adds a living garden
in the style of Viva Piñata. What you build determines which wild Pokémon
appear at the edge of your garden, come in for a visit, and decide to stay.

The first playable goal is one garden and one Caterpie. Grow a leafy tree,
leave out Leaf Clusters, and give your visitor a Sheltered Branch to claim.

**Phase 0** sets out the design and project rules. This checkout has no mod
code or Gradle wrapper yet.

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

Gradle will fetch Cobblemon from [the Cobblemon releases repository](https://artefacts.cobblemon.com/releases)
using this dependency declaration.

```gradle
modImplementation("com.cobblemon:fabric:1.8.4+1.21.1")
```

## Build and run

Once the build files and Gradle wrapper are in place, use JDK 21 and run
these commands from the project folder. The wrapper (`./gradlew`) runs the
version of Gradle selected by the project.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Compile the mod, run checks, and package the mod into a JAR file. |
| `./gradlew test` | Run the automated tests. |
| `./gradlew runClient` | Launch Minecraft with the mod for local testing. |

## Docs

- [Design overview](docs/design/overview.md) covers the garden rules, Caterpie's visit, and how the game will remember residents.
- [Phase 0 walkthrough](docs/design/overview.md#phase-0-walkthrough) explains the four files in this first commit.
- [Coding agent guide](AGENTS.md) explains how to make changes and verify game APIs.
