# Working on PokeGarden

## Keep changes easy to review

- Write Java only. Do not add Kotlin source files.
- Keep diffs small and clean. Work on one phase per branch.
- Never push feature work directly to `main`. Use a feature branch and open a
  pull request. The owner reviews and merges it.
- Every phase must add a plain-English walkthrough in `docs/`. Explain each
  new file and concept for someone learning Java. Explain why each change is
  needed and how to follow it through the code.
- Follow the [design overview](docs/design/overview.md) for gameplay rules
  and the [README](README.md) for dependency versions.

## Verify APIs before writing code

Never invent a Cobblemon or Minecraft API. Source notes in the design
overview are leads only. Before using any Cobblemon API, inspect the actual
compiled classes Gradle resolved for `com.cobblemon:fabric:1.8.4+1.21.1`.

1. Find the JAR in the Gradle cache. A JAR is an archive containing compiled
   Java classes. Start with this search.

   ```sh
   find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches" -type f -name '*1.8.4*1.21.1*.jar'
   ```

2. Confirm the artifact and version. Use `jar tf <jar>` to list the contents.
   If the classes are inside another JAR, extract that inner JAR in a temporary
   folder. If Fabric Loom has remapped names, inspect the version used by the
   project's compile classpath with Mojang official mappings.
3. Run `javap -classpath <jar> <class>`. Replace `<jar>` with the archive
   path and `<class>` with the full Java class name, including its package.
   This shows the fields and methods Java can actually call. Check every event,
   callback type, method name, parameter type and order, and return type.
   Inspect the event class too before relying on cancellation.
4. Verify every Minecraft API used against the mapped Minecraft 1.21.1
   classes with `javap`. Check that the Java code compiles against those
   dependencies.
5. Record the verified signatures, artifact versions, and how you checked
   them in the phase walkthrough. If you cannot verify a call, leave it out
   and document what is missing.

## Keep the simulation independent of species

- Store species rules as data. Use namespaced IDs such as `species:caterpie`.
  Combine typed checks (leaves) into trees with `all`, `any`, and `not`.
  Never add species-named gameplay scripts or species-specific branches in
  core simulation logic.
- Keep `RequirementEvaluator` pure. Given the same inputs it must return the
  same `RequirementResult` with `passed`, `current`, `target`, and `reason`.
  It never changes lifecycle state, increments counters, or changes the world.
- A separate `LifecycleCoordinator` uses those results to move a managed
  Pokémon through Absent → Appearing → Visitor → Resident.
- The server owns the authoritative state. Keep the managed record in
  world data. The live entity represents that record.
- Scope visit counters to `current_visit`. Check that a successful event
  belongs to this visitor and visit, then count each event ID only once.
- Isolate all Cobblemon calls in `integration/CobblemonAdapter`. Keep
  Cobblemon-specific details out of the evaluator and coordinator.
