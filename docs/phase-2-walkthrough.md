# Phase 2 — Place a garden and count its habitat

Two players in one world share one garden. The server remembers where it
is and what rank it has. Each time someone asks to inspect it, the server
looks at the blocks that are there now. This phase measures the habitat.
The visitor rules in the [design overview](design/overview.md) come later.

## Try it in a world

Run `./gradlew runClient` on a computer with a display. Make a Creative
test world with commands enabled. On a multiplayer server, anyone can
inspect. You need permission level 2 or higher to define or change rank.

1. Run `/pokegarden inspect` before defining anything. You should see
   “No garden defined” and a hint about the define command.
2. Stand where you want the center and run `/pokegarden define`. The
   center is the block containing your feet. The message gives the
   dimension, coordinates, radius 16 and starting rank 1.
3. Run `/pokegarden inspect` and write down the three counts. Natural
   terrain counts too. For an easy experiment, build in empty space well
   inside the garden, away from other logs and leaves.
4. Place six moss blocks and a stack of two oak logs. Put an oak leaves
   block directly on top of the stack. Inspect again. Expect six more
   meadow tiles, **one** more leafy tree and **one** more sheltered
   branch. Move the leaves to the side of the upper log. The tree still
   counts, but the branch loses its shelter.
5. Try `/pokegarden rank 0`, then `/pokegarden rank -1`. The second
   command should fail. Save and quit, reopen the world and inspect.
   The location and rank 0 should survive.
6. Set rank 3, walk elsewhere and run `/pokegarden define` again.
   This moves the same garden, even between dimensions. Its ID and rank
   stay the same. Blocks stay where you built them.
7. To try a partial scan, move far enough away for some garden chunks to
   unload. Other players or spawn chunks can keep them loaded. Inspect
   from afar, then return and inspect again. A partial count can miss a
   tree or split one tree into two if the connecting logs are missing.

## Follow a command through Java

### 1. Register two listeners

Open [PokeGardenMod.java](../src/main/java/dev/ghstnte/pokegarden/PokeGardenMod.java).
The Phase 1 capture listener stays in place. The next two lines tell
Fabric what to do when particular events occur.

- `SERVER_STARTED.register(GardenManager::get)` asks for the manager once
  the server has its worlds. The double colon means “use this existing
  method as the callback.” Fabric supplies the server. Minecraft keeps
  the loaded manager in world storage, so the callback can ignore the
  return value.
- `CommandRegistrationCallback.EVENT.register(...)` runs when Fabric
  builds the command list. The arrow starts a small function. Fabric
  passes three things to it. We only need the dispatcher, the object
  that matches typed commands to Java methods.

### 2. Read the command tree

In [GardenCommands.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenCommands.java),
start with `register`. **Brigadier** is Minecraft's command parser. It
breaks text into words and walks a tree. For `/pokegarden rank 3`, follow
`literal("pokegarden")` → `literal("rank")` → `argument("n", ...)`.

- A literal is a fixed word. Each `then` adds a possible next step.
  An argument is a value that can change. `integer(0)` sets the lowest
  allowed number. `getInteger(context, "n")` retrieves the parsed 3.
- `requires` checks who may use that branch. Putting it on `define` and
  `rank` leaves `inspect` open to everyone.
- `executes` runs the selected method. The context holds the parsed
  arguments and the source, meaning whoever issued the command.
  `getPlayerOrException()` gives us a player or lets Minecraft explain
  why a console cannot define a center. We read that player's actual
  dimension and block position.
- `inspect` and `rank` both check for an undefined garden. `inspect`
  asks the server for the saved dimension, even if you have since moved.
  If the dimension is unavailable, it shows the definition and reports
  the failure. Otherwise it calls the scanner once.
- `describe` builds the shared part of the message. `Component.literal`
  turns text into Minecraft chat text. The function `() -> ...` supplies
  a success message when needed. The final boolean requests an operator
  broadcast for changes and keeps an inspection private. The handlers
  return 1 for success and 0 for a reported failure.

### 3. Work out which blocks belong

[GardenState.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenState.java)
is a Java **record**, a small group of values that belong together. Java
writes the constructor, accessors such as `rank()` and a comparison of
all the values for us. Our record holds the stable ID `pokegarden:shared`,
a dimension key such as `minecraft:overworld`, a `BlockPos` for the
center, the bounds and the rank.

The short `public GardenState { ... }` block runs during construction.
It keeps an immutable position so another piece of code cannot move the
center by changing the original position. It also rejects a negative
rank, even if future Java code skips Brigadier. `withRank` returns a new
record with the other four values copied across.

[GardenBounds.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenBounds.java)
uses just numbers. Imagine stacking 33 identical circles, one at the
center height, 16 below and 16 above. Both end layers and the outer rim
belong to the garden. The constructor rejects negative distances.

`dx`, `dy` and `dz` are offsets. Subtract the center coordinates from a
block's coordinates to get them. X and Z run along the ground. Y goes up.
For the default garden, `containsOffset` requires both of these checks.

- The height difference is between −16 and 16, inclusive.
- The squared horizontal distance `dx * dx + dz * dz` is at most
  `16 * 16`. At (16, 0, 0) the sum is 256, right on the rim. At
  (16, 0, 1) it is 257, outside. Squaring avoids a square root.
  Casting to `long` gives the multiplications room for large coordinates.

### 4. Read the blocks once

A **datapack** supplies game data as files. A **block tag** is a named
set of blocks. Open [meadow.json](../src/main/resources/data/pokegarden/tags/block/meadow.json).
The folder `pokegarden` gives the namespace and the filename gives the
name. Together they make `#pokegarden:meadow`. The hash means a tag.
`values` lists grass blocks and moss blocks. `"replace": false` lets
this list add to earlier definitions. A world datapack can extend the same
tag without changing Java. Logs and leaves use Minecraft's own
`#minecraft:logs` and `#minecraft:leaves`.

In [GardenScanner.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenScanner.java),
`MEADOW` holds the name of our tag in the block registry, Minecraft's
catalog of blocks. Follow `scan` from the top.

1. Clip the vertical range to the dimension's build limits. The maximum
   build height is the first invalid Y, so subtract one.
2. The two outer `for` loops try X and Z offsets from −16 through 16.
   Each vertical column has the same footprint. Check it once at
   `dy = 0`. The inner Y loop handles the height. `continue` skips to
   the next iteration when the column is outside the circle.
3. A chunk covers 16 by 16 horizontal blocks. Convert world X and Z to
   chunk coordinates with `blockToSectionCoord`, which handles negatives
   too. `getChunkNow` returns a loaded chunk or `null`. If it is missing,
   set `complete` to false and skip that column. We never request a load.
4. Read each block from that chunk. `block.is(MEADOW)` tests membership
   and `++` adds one for a match, even below the surface. Store log and
   leaf positions in separate sets. A set keeps each position once and
   can quickly answer “is this position here?”
5. `summarize` turns those sets into a `Result`. Only blocks inside the
   scanned volume can help. For example, leaves just above the top
   layer cannot shelter a log on that layer.

A full scan can read 797 columns × 33 layers = 26,301 blocks. A **tick**
is one step of the game simulation. Doing all that work on every tick
would repeat it even when nobody needs the answer. Only `inspect` asks
for a scan in Phase 2. The counts disappear after use, so the next
inspection sees any changes. A future lifecycle check can read
`complete()` before trusting a result.

### 5. Count a whole tree once

The second half of the scanner uses **flood fill**, the same idea as a
paint bucket filling a connected region. Here the region consists of
logs touching by a face. Each block has six faces. Corners and diagonal
contacts do not connect logs.

1. Start at a log. `visited.add(start)` returns false if we have already
   seen it. The `!` reverses that answer so we skip old starting points.
2. Add a new start to `pending`, a queue of logs waiting for a turn.
   While the queue has work, remove its first log. Check directly above
   it for leaves and count one sheltered branch if they are there.
3. Look in each of the six directions. A neighboring leaf makes the
   whole group leafy. An unseen neighboring log joins the queue.
   Marking it visited immediately prevents loops, even in a thick trunk.
4. Finish the entire group before adding one tree if `leafy` is true.
   Two trunks joined by logs count together. A bare group counts zero.
   A single tree can contain several sheltered branches.

### 6. Save the garden with the world

[GardenManager.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenManager.java)
extends `SavedData`, Minecraft's base class for extra information saved
with a world. Even single-player has a server. Keeping one official
record there lets everyone see the same changes and keeps separate
worlds independent.

- Both `get` methods find the same manager. One takes a server and
  chooses the Overworld's storage. The other takes storage directly so
  tests can supply a temporary folder. The garden's own dimension still
  decides where to scan.
- `computeIfAbsent` checks memory first. On the first request, Minecraft
  can load `data/pokegarden.dat` in the world folder or create an empty
  manager. The `Factory` supplies the constructor and the load method.
  Its third argument selects Minecraft's data version handling. We use
  `SAVED_DATA_COMMAND_STORAGE` for the generic saved values. Vanilla
  1.21.1 calls the supplied data fixer on disk reads. This choice does
  not teach Minecraft how to migrate future changes to our own fields.
- An empty manager has `garden == null`. The first `define` creates a
  rank 1 record. Later calls copy the existing ID and rank to the new
  location. Both `define` and `setRank` call `setDirty()`. This tells
  Minecraft to write the changed manager at the next save.
- `save` writes named values into a `CompoundTag`, a container in
  Minecraft's **Named Binary Tag** (NBT) file format. Follow one pair of
  lines at a time between `save` and `load`. For example,
  `putInt("Rank", ...)` pairs with `getInt("Rank")`. The dimension key
  becomes text and `asLong()` packs three coordinates into one number.
  `BlockPos.of` unpacks it. Minecraft also passes a registry lookup
  provider. These simple values need no lookups.

## Run the tests

Use the [Phase 1 JDK setup](phase-1-walkthrough.md#build-it) and run
`./gradlew test build`. Open `build/reports/tests/test/index.html` to
see each test. The two existing startup and metadata tests run alongside
nine new JUnit 5 tests.

- [GardenBoundsTest.java](../src/test/java/dev/ghstnte/pokegarden/garden/GardenBoundsTest.java)
  checks the center, rim, corners, height limits and invalid distances.
  This entire calculation runs in plain Java.
- [GardenScannerTest.java](../src/test/java/dev/ghstnte/pokegarden/garden/GardenScannerTest.java)
  gives `summarize` small sets of positions. Try tracing the four-log
  square on paper. Two branches qualify, but all four logs are connected.
  The other tests cover side leaves, diagonals and a partial result.
- [GardenManagerTest.java](../src/test/java/dev/ghstnte/pokegarden/garden/GardenManagerTest.java)
  checks rank validation, moving between dimensions and persistence.
  JUnit's `@TempDir` supplies a fresh folder. The test saves to disk,
  opens a new storage object so it cannot reuse the old in-memory value,
  then repeats after changing rank to zero. Minecraft can read and write
  this NBT with an empty registry lookup and no game launch.

A separate headless check used a temporary Mockito harness with a real
Brigadier dispatcher and simulated server, player and chunks. It checked
permission failures, missing gardens, rank limits, missing dimensions,
partial scans and a scan clipped at the world floor. It is separate from
the JUnit count. Use the in-game steps above to check real terrain.

## Check the APIs yourself

The build uses JDK 21, Minecraft 1.21.1 with Mojang official mappings,
Loom 1.17.21, Fabric Loader 0.20.1, Fabric API 0.116.6+1.21.1 and
Brigadier 1.3.10. The Fabric command module is 2.2.28+6ced4dd919,
lifecycle events 2.6.0+0865547519 and API base 0.4.42+6573ed8c19.
Cobblemon stays at `com.cobblemon:fabric:1.8.4+1.21.1`. This phase
adds no Cobblemon calls.

I checked the JARs on Gradle's `sourceSets.main.compileClasspath`.
After building, these Bash commands find the mapped archives in Loom's
cache and the Brigadier library in Gradle's cache. `jar tf` lists files.
`javap` reads the compiled methods and fields. Use `-c` to see how a
method works. For example, `getChunkNow` checks the cache and already
available chunks. It can return `null`. The disk reader calls
`DataFixTypes.update`. The quotes around names containing `$` keep
Bash from treating part of a nested class name as a variable.

```sh
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
mc=$(find .gradle/loom-cache -name 'minecraft-merged-*-1.21.1-*.jar' ! -name '*-sources.jar' -print -quit)
fabric=$(find .gradle/loom-cache -name 'fabric-*.jar' ! -name '*-sources.jar' | paste -sd:)
brig=$(find "$cache/modules-2" -name 'brigadier-1.3.10.jar' -print -quit)
cp="$mc:$fabric:$brig"
jar tf "$mc" | grep -E 'SavedData|/tags/block/(logs|leaves).json'
javap -classpath "$cp" net.minecraft.world.level.saveddata.{SavedData,'SavedData$Factory'}
javap -classpath "$cp" -c net.minecraft.world.level.storage.DimensionDataStorage
javap -classpath "$cp" -c net.minecraft.server.level.ServerChunkCache
javap -classpath "$cp" net.minecraft.core.{BlockPos,Vec3i,Direction,SectionPos}
javap -classpath "$cp" net.minecraft.world.level.block.state.{BlockState,'BlockBehaviour$BlockStateBase'}
javap -classpath "$cp" net.minecraft.commands.{Commands,CommandSourceStack}
javap -classpath "$cp" net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
javap -classpath "$cp" net.fabricmc.fabric.api.event.lifecycle.v1.{ServerLifecycleEvents,'ServerLifecycleEvents$ServerStarted'}
javap -classpath "$cp" com.mojang.brigadier.{CommandDispatcher,builder.ArgumentBuilder,arguments.IntegerArgumentType}
```

Here are the verified signatures, with package names and most modifiers
omitted for readability. Read `Class.method(inputs) → output` from left
to right. A field has a type but no parentheses. `T` stands for the type
supplied by the caller. Some methods come from a parent class or interface.

### Registration and feedback

```text
CommandRegistrationCallback.EVENT → Event<CommandRegistrationCallback>
CommandRegistrationCallback.register(CommandDispatcher<CommandSourceStack>, CommandBuildContext, Commands.CommandSelection) → void
ServerLifecycleEvents.SERVER_STARTED → Event<ServerLifecycleEvents.ServerStarted>
ServerLifecycleEvents.ServerStarted.onServerStarted(MinecraftServer) → void
Event<T>.register(T) → void
CommandDispatcher<S>.register(LiteralArgumentBuilder<S>) → LiteralCommandNode<S>
Commands.literal(String) → LiteralArgumentBuilder<CommandSourceStack>
Commands.argument(String, ArgumentType<T>) → RequiredArgumentBuilder<CommandSourceStack, T>
ArgumentBuilder<S,T>.then(ArgumentBuilder<S, ?>) → T
ArgumentBuilder<S,T>.requires(Predicate<S>) → T
ArgumentBuilder<S,T>.executes(Command<S>) → T
Command<S>.run(CommandContext<S>) → int, throws CommandSyntaxException
CommandContext<S>.getSource() → S
IntegerArgumentType.integer(int) → IntegerArgumentType
IntegerArgumentType.getInteger(CommandContext<?>, String) → int
CommandSourceStack.hasPermission(int) → boolean
CommandSourceStack.getPlayerOrException() → ServerPlayer, throws CommandSyntaxException
CommandSourceStack.getServer() → MinecraftServer
CommandSourceStack.sendSuccess(Supplier<Component>, boolean) → void
CommandSourceStack.sendFailure(Component) → void
Component.literal(String) → MutableComponent
ServerPlayer.serverLevel() → ServerLevel
Entity.blockPosition() → BlockPos
Level.dimension() → ResourceKey<Level>
MinecraftServer.getLevel(ResourceKey<Level>) → ServerLevel
```

### Blocks, bounds and tags

```text
BlockPos(int, int, int)
BlockPos.immutable() → BlockPos
Vec3i.getX(), getY(), getZ() → int
Vec3i.toShortString() → String
BlockPos.above() → BlockPos
BlockPos.relative(Direction) → BlockPos
Direction.values() → Direction[]
LevelHeightAccessor.getMinBuildHeight(), getMaxBuildHeight() → int
ServerLevel.getChunkSource() → ServerChunkCache
SectionPos.blockToSectionCoord(int) → int
ServerChunkCache.getChunkNow(int, int) → LevelChunk
LevelChunk.getBlockState(BlockPos) → BlockState
BlockBehaviour.BlockStateBase.is(TagKey<Block>) → boolean
BlockTags.LOGS, BlockTags.LEAVES → TagKey<Block>
Registries.BLOCK → ResourceKey<Registry<Block>>
ResourceLocation.fromNamespaceAndPath(String, String) → ResourceLocation
TagKey.create(ResourceKey<? extends Registry<T>>, ResourceLocation) → TagKey<T>
```

### Storage and tests

```text
MinecraftServer.overworld() → ServerLevel
ServerLevel.getDataStorage() → DimensionDataStorage
DimensionDataStorage.computeIfAbsent(SavedData.Factory<T>, String) → T
SavedData()
SavedData.Factory<T>(Supplier<T>, BiFunction<CompoundTag, HolderLookup.Provider, T>, DataFixTypes)
DataFixTypes.SAVED_DATA_COMMAND_STORAGE → DataFixTypes
SavedData.setDirty() → void
SavedData.isDirty() → boolean
SavedData.save(CompoundTag, HolderLookup.Provider) → CompoundTag
CompoundTag.putString(String, String), putLong(String, long), putInt(String, int) → void
CompoundTag.contains(String) → boolean
CompoundTag.getString(String) → String
CompoundTag.getLong(String) → long
CompoundTag.getInt(String) → int
BlockPos.asLong() → long
BlockPos.of(long) → BlockPos
Registries.DIMENSION → ResourceKey<Registry<Level>>
ResourceKey.create(ResourceKey<? extends Registry<T>>, ResourceLocation) → ResourceKey<T>
ResourceKey.location() → ResourceLocation
ResourceLocation.toString() → String
ResourceLocation.parse(String) → ResourceLocation
SharedConstants.tryDetectVersion() → void
DataFixers.getDataFixer() → DataFixer
HolderLookup.Provider.create(Stream<HolderLookup.RegistryLookup<?>>) → HolderLookup.Provider
DimensionDataStorage(File, DataFixer, HolderLookup.Provider)
DimensionDataStorage.save() → void
```
