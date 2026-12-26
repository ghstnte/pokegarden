# Phase 3 — Why does Caterpie need one more tile?

Try reading one line of the inspection report all the way back to its
source. The **5** comes from the blocks in your world. The **6** comes
from a file. Java compares those numbers and explains the difference.

```text
Meadow tiles: 5 / 6 FAIL (need 1 more)
```

## Try it in a world

Use the [Phase 2 instructions](phase-2-walkthrough.md#try-it-in-a-world)
to define a rank 1 garden. Work somewhere with no other grass, moss or trees
in range. Keep the garden chunks loaded.

1. Place five moss blocks, an oak log and oak leaves directly above the log.
   Run `/pokegarden inspect`. The usual summary should show five meadow
   tiles, one leafy tree and one sheltered branch.
2. Run `/pokegarden inspect caterpie`. Look below the summary for the
   following lines. Open chat and scroll up if the first lines have moved
   off the screen.

```text
species:caterpie
Appearance ALL: 2 / 3 FAIL (all must pass)
  Garden rank: 1 / 1 PASS (met)
  Meadow tiles: 5 / 6 FAIL (need 1 more)
  Leafy trees: 1 / 1 PASS (met)
Visit ALL: 0 / 3 FAIL (all must pass)
  ALL: 2 / 3 FAIL (all must pass)
    Garden rank: 1 / 1 PASS (met)
    Meadow tiles: 5 / 6 FAIL (need 1 more)
    Leafy trees: 1 / 1 PASS (met)
  Reachable Leaf Clusters: ? / 1 UNKNOWN (visit facts unavailable)
  Entry path exists: ? / 1 UNKNOWN (visit facts unavailable)
Resident ALL: 0 / 2 UNKNOWN (all must pass)
  Leaf Clusters eaten this visit: ? / 3 UNKNOWN (visit facts unavailable)
  Sheltered Branch claimed: ? / 1 UNKNOWN (visit facts unavailable)
```

3. Add a sixth moss block and inspect Caterpie again. Appearance now passes.
   The visit line changes to `1 / 3 UNKNOWN`. One condition is confirmed.
   The server still needs to find a reachable lure and check the entry path.
4. Try `/pokegarden rank 0` as an operator and inspect again. Follow the
   rank failure in both places. Restore rank 1 when you finish.

A question mark means the answer is unavailable. The scanner can see a
sheltered branch, but only a visitor can claim one. Phase 4 will supply the
lure, path, meal and claim facts. This command never spawns, feeds or moves
a Pokémon. The three sections are separate questions you can ask at any time.

## Read the data

Open [caterpie.json](../src/main/resources/data/pokegarden/ecology/caterpie.json).
**JSON** is a text format. Braces `{}` hold an object, a collection of
named fields. A colon pairs a name with a value. Commas separate entries.
Square brackets `[]` hold an ordered list called an array. Quotation marks
mean text. For example, `6` is a number and `"6"` is text.

The outer object names the species and gives three **requirement trees**.
Start at `appearance` and follow the branches down to individual checks,
called **leaves**. A group combines the answers of its children.

| Shape | What it asks |
| --- | --- |
| `{"all": [ ... ]}` | Does every child pass? |
| `{"any": [ ... ]}` | Does at least one child pass? |
| `{"not": { ... }}` | Does the single child fail? |
| `{"ref": "appearance"}` | Are the appearance conditions still true? Only available inside `visit`. |

The dots stand for other nodes. Both arrays must contain at least one node.
Caterpie needs `all` for each stage. A different rule could combine `any`
and `not`. For example, this practice rule accepts rank 2 or higher, or a
garden with no leafy trees.

```json
{
  "any": [
    { "kind": "garden_rank", "target": 2 },
    { "not": { "kind": "plant_count", "id": "plant:leafy_tree", "target": 1 } }
  ]
}
```

The `kind` tells Java which fact to read. A `target` is the minimum.
The part before the colon in an ID is its **namespace**. For example,
`terrain:meadow` names the ecology fact the scanner gets from the
`#pokegarden:meadow` block tag. The ecology ID `item:leaf_cluster` stands
for the planned Minecraft item `pokegarden:leaf_cluster`.

| Kind | Required fields besides `kind` | Caterpie's question |
| --- | --- | --- |
| `garden_rank` | `target` | Rank at least 1? |
| `terrain_tile_count` | `id` = `terrain:meadow`, `target` | At least 6 tiles? |
| `plant_count` | `id` = `plant:leafy_tree`, `target` | At least 1 tree? |
| `loose_item_count` | `id` = `item:leaf_cluster`, `reachable` = `true`, `target` | At least 1 reachable lure? |
| `path_exists` | None | Is there a valid entry path? |
| `item_consumed_count` | `id` = `item:leaf_cluster`, `scope` = `"current_visit"`, `target` | At least 3 meals this visit? |
| `structure_claimed` | `id` = `structure:sheltered_branch` | Has the visitor claimed a branch? |

This is **data-driven** design. Change the meadow target in one file and
both habitat checks use the new number. To experiment, copy the file to
`data/pokegarden/ecology/caterpie.json` inside an enabled server datapack
with higher priority, change 6 to 7 and run `/reload`. Inspect again.
The whole file replaces the bundled one. Remove the override and reload
to go back. Validation runs when someone inspects the species. Phase 3
recognizes only `species:caterpie` and the IDs above. Adding a new kind
of fact also requires Java code to measure it.

## Follow a command through the code

### 1. Take one snapshot

In [GardenCommands.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenCommands.java),
`var` lets Java work out the type returned by `Commands.literal`. The loop
adds a command word for each name in `SpeciesRuleLoader.SPECIES`. Plain
`inspect` passes `null`, meaning no species was requested. Both versions
check for a defined garden and available dimension, then scan once.
The plain command returns after sending the summary. It works even if
the ecology file is broken.

[GardenSnapshot.java](../src/main/java/dev/ghstnte/pokegarden/ecology/GardenSnapshot.java)
is a **record**, a Java way to keep related values together. Java creates
the constructor, readers like `rank()` and an `equals` method that compares
the contents. Each field is fixed after construction. This record contains
numbers, a true or false value and an `Optional` holding another record.
There are no live blocks or editable collections inside it.

`complete` comes from the scanner. A partial scan can miss a tree or split
one connected trunk into two. The summary still gives the observed counts
with a warning. The evaluator leaves both habitat counts unknown. Rank is
saved separately and remains usable.

`Optional.empty()` means we have no visit facts yet. Tests can pass
`Optional.of(new VisitFacts(1, 2, false, true))` for one reachable lure,
two meals, no claim and an open path. When the server supplies those
numbers, it must count each successful meal event ID once for the right
visitor and visit. Only reachable lures go in the first number.

### 2. Load and check the file

[SpeciesRuleLoader.java](../src/main/java/dev/ghstnte/pokegarden/ecology/SpeciesRuleLoader.java)
asks the server's current resource manager for
`pokegarden:ecology/caterpie.json`. Its `ResourceProvider` interface lets us
ask for one file. The `try` block closes the reader even when loading fails.

Gson is the JSON library already on the game's classpath. `parse` uses
its `JsonReader` in strict mode. `read` peeks at the next piece of input.
For an object it reads name and value pairs, rejecting repeated names.
For an array it reads values in order. It calls itself to read each nested
value. A Gson adapter handles simple values like numbers and strings.
The depth check stops unreasonable nesting beyond 64 levels. The final
peek checks that the document ends after one value.

[ContentValidator.java](../src/main/java/dev/ghstnte/pokegarden/ecology/ContentValidator.java)
checks what the JSON means. Read `validate` first. It checks the species
against the filename, then builds appearance before visit. This lets
`node` reuse the finished appearance tree at a reference. Passing `null`
for the other stages keeps a reference from pointing back to itself.

- `node` checks the group shape and visits each child. The number of
  children already added gives the next array position, starting at zero.
- `leaf` matches the lowercase kind to one of the allowed Java names.
  `Locale.ROOT` makes this independent of the server's language setting.
  Each supported kind currently has at most one allowed content ID.
- `fields` catches misspellings and extra keys. `object` and `text` require
  the right type. `target` accepts whole number literals from 0 through
  2,147,483,647, the largest Java `int`. A fraction or an oversized number
  cannot silently turn into a different target.
- `invalid` builds an exception, a Java object explaining why work stopped.
  The command catches it and sends the message to the person inspecting.

For example, try reading this error from left to right.

```text
negative-target.json resident.all[1].target expected integer from 0 to 2147483647, got -3
```

Open the named file, find `resident`, then `all`, then its **second**
child. Change that child's `target`. A missing field says `<missing>`.
For broken JSON punctuation, Gson gives a path starting at `$` (the whole
document) and usually a line and column. Check the punctuation just before
that spot too.

### 3. Walk the tree

[SpeciesRules.java](../src/main/java/dev/ghstnte/pokegarden/ecology/SpeciesRules.java)
keeps the species ID and three trees together.
[Requirement.java](../src/main/java/dev/ghstnte/pokegarden/ecology/Requirement.java)
is a **sealed interface**. Java knows every requirement is either a
`Leaf` or a `Group`. An `enum` lists fixed choices. `Kind` lists the
seven checks with their IDs and labels. `Operator` lists the three ways
to combine checks. A group makes a read-only copy of its child list
with `List.copyOf` and checks the number of children.

Open [RequirementEvaluator.java](../src/main/java/dev/ghstnte/pokegarden/ecology/RequirementEvaluator.java)
at `evaluate`. A `switch` selects the matching case. Trace appearance
with rank 1, five tiles and one tree.

1. The root is a group. `stream()` lets Java process its children in
   order. `map(child -> evaluate(child, garden))` calls the same method
   for each child. A method calling itself on smaller parts is called
   **recursion**. `toList()` collects every result, including the ones
   after the first failure.
2. At a leaf, recursion stops. `check` looks up the fact. On an
   `Optional`, `map` reads a value only when present. For a yes or no
   question, `? 1 : 0` means use 1 for yes and 0 for no. The target is 1.
3. For meadow tiles, `5 >= 6` is false. Subtract 5 from 6 to get the
   shortfall. The other two leaves pass.
4. Back at the group, `yield` returns the value of `combine` from the
   switch case. Two children passed and `ALL` needs three. The group fails.

[RequirementResult.java](../src/main/java/dev/ghstnte/pokegarden/ecology/RequirementResult.java)
keeps the label, status, current number, target, reason and a read-only
list of child results. A leaf has an empty list. `passed()` is true
only for `PASS`. An unknown leaf reserves zero in the integer field.
Always check the status before treating that zero as a measurement.

For `ALL` and `ANY`, the current number counts confirmed passes.
`ALL` needs every child and `ANY` needs one. `NOT` needs one confirmed
failure. With one child, subtracting passes and unknowns from 1 counts
the failures. If a group already has enough successes it passes. If
even all the unknowns together cannot get it there, it fails. Otherwise
it stays unknown. This also keeps `NOT` from passing on a missing fact.

The evaluator is **pure**. Give it the same tree and snapshot twice and
it gives equal results. It reads no clock, world or files. It cannot
credit a meal or advance a visitor. Ten people asking for progress
still see two meals if the visitor has eaten twice. A future
`LifecycleCoordinator` will decide when a passing result changes state.

### 4. Turn answers into chat text

[RuleInspection.java](../src/main/java/dev/ghstnte/pokegarden/garden/RuleInspection.java)
uses a `StringBuilder` to assemble one message. `describe` evaluates the
three stages. `append` prints one result and calls itself on each child,
adding two spaces per level. An unavailable leaf gets `?`. A group can
still show how many conditions have passed so far. The command wraps
the text in `Component.literal` and sends it privately.

## Run the checks

With [JDK 21 selected](phase-1-walkthrough.md#build-it), run
`./gradlew test build` and open `build/reports/tests/test/index.html`.
There are 11 earlier tests and 41 new cases. JUnit 5.14.5 runs each
row of a `@CsvSource` as a separate example for a parameterized test.

- [RequirementEvaluatorTest.java](../src/test/java/dev/ghstnte/pokegarden/ecology/RequirementEvaluatorTest.java)
  supplies the bundled file through Minecraft's in-memory resource provider.
  It tests both sides of the thresholds, unavailable facts, repeated reads
  and the practice tree above. Compare the two snapshots in the purity test.
- [SpeciesRuleLoaderTest.java](../src/test/java/dev/ghstnte/pokegarden/ecology/SpeciesRuleLoaderTest.java)
  expects errors and checks the filename, path and problem. In the test
  [fixtures](../src/test/resources/ecology/), `malformed.json` leaves out a
  value, `unknown-item.json` names a rock and `negative-target.json` asks
  for −3 meals. These deliberately broken examples stay outside the mod JAR.
- [RuleInspectionTest.java](../src/test/java/dev/ghstnte/pokegarden/garden/RuleInspectionTest.java)
  checks the text for a shortfall and compares an unknown meal count
  with a measured zero.

A separate temporary headless check ran both commands through Brigadier
with a simulated server, chunks and resource manager. It counted block
reads, changed a target between inspections, then supplied an invalid
item ID and checked that plain inspection still worked. Use the steps at
the top to try a real world.

## Check the game APIs

I checked Gradle's `sourceSets.main.compileClasspath` with JDK 21,
Minecraft 1.21.1 using Mojang official mappings, Loom 1.17.21, Fabric
Loader 0.20.1, Fabric API 0.116.6+1.21.1, Brigadier 1.3.10 and Gson
2.10.1. Cobblemon stays at `com.cobblemon:fabric:1.8.4+1.21.1`. This
phase adds no calls to Cobblemon and no dependencies.

After building, use Bash to find the mapped game JAR. `jar tf` lists the
classes. `javap` shows the methods Java can call. The `-c` option also
shows how `openAsReader` obtains the resource and opens its reader.

```sh
mc=$(find .gradle/loom-cache -name 'minecraft-merged-*-1.21.1-*.jar' ! -name '*-sources.jar' -print -quit)
brig=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2" -name 'brigadier-1.3.10.jar' -print -quit)
jar tf "$mc" | grep -E '/(ResourceManager|ResourceProvider|Resource|MinecraftServer).class$'
javap -classpath "$mc" net.minecraft.{server.MinecraftServer,resources.ResourceLocation}
javap -classpath "$mc" -c net.minecraft.server.packs.resources.{ResourceManager,ResourceProvider,Resource,IoSupplier}
javap -classpath "$mc" net.minecraft.{commands.Commands,commands.CommandSourceStack,network.chat.Component}
javap -classpath "$brig" com.mojang.brigadier.{CommandDispatcher,builder.ArgumentBuilder,context.CommandContext}
```

These are the verified signatures with package names shortened.
`ResourceManager` extends `ResourceProvider`, so the loader accepts the
server's manager and the test's smaller provider. The two-argument
`Resource` constructor stores a pack and a function supplying a stream.
The test supplies `null` for the pack because it reads only the stream.

```text
MinecraftServer.getResourceManager() → ResourceManager
ResourceLocation.fromNamespaceAndPath(String, String) → ResourceLocation
ResourceLocation.toString() → String
ResourceProvider.openAsReader(ResourceLocation) → BufferedReader, throws IOException
ResourceProvider.fromMap(Map<ResourceLocation, Resource>) → ResourceProvider
Resource(PackResources, IoSupplier<InputStream>)
IoSupplier<T>.get() → T, throws IOException
Commands.literal(String) → LiteralArgumentBuilder<CommandSourceStack>
ArgumentBuilder<S,T>.then(ArgumentBuilder<S, ?>) → T
ArgumentBuilder<S,T>.executes(Command<S>) → T
CommandContext<S>.getSource() → S
CommandSourceStack.getServer() → MinecraftServer
MinecraftServer.getLevel(ResourceKey<Level>) → ServerLevel
CommandSourceStack.sendSuccess(Supplier<Component>, boolean) → void
CommandSourceStack.sendFailure(Component) → void
Component.literal(String) → MutableComponent
CommandDispatcher<S>.execute(String, S) → int, throws CommandSyntaxException
Component.getString() → String
```

The [Phase 2 signature list](phase-2-walkthrough.md#check-the-apis-yourself)
covers the existing scanner, garden storage and registration calls.
