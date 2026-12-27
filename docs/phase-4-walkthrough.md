# Phase 4 — Follow a Leaf Cluster from the ground to a saved meal

Try the [desktop checklist](first-playable-test-checklist.md) to see the
whole visit. To follow the Java, open
[the source folder](../src/main/java/dev/ghstnte/pokegarden) and start
with `GardenSimulation.tick` in `garden/`. Imagine a visitor with two meals
and a third Leaf Cluster lying at its feet. Which line earns meal three?
Which line makes the visitor a resident? They run at different times.

## Find the pieces at startup

1. [fabric.mod.json](../src/main/resources/fabric.mod.json) names two
   **entrypoints**. Fabric calls each one's `onInitialize()` as the mod
   starts. [PokeGardenMod.java](../src/main/java/dev/ghstnte/pokegarden/PokeGardenMod.java)
   connects the adapter, the clock, the world data and the commands.
   `GardenSimulation::tick` means “call this method later with the server.”
2. [GardenItems.java](../src/main/java/dev/ghstnte/pokegarden/GardenItems.java)
   handles the part that needs Minecraft's writable item registry.
   A registry is a catalog. `new Item.Properties()` chooses ordinary item
   defaults. `Registry.register` gives that item the name
   `pokegarden:leaf_cluster` and returns the item itself. Java initializes
   the `static final` field once when Fabric creates this entrypoint.
   The creative menu callback adds it to Ingredients. The same registered
   object is what the scanner looks for and what `/give` produces.
3. Under [resources](../src/main/resources), open
   [the model](../src/main/resources/assets/pokegarden/models/item/leaf_cluster.json).
   The parent supplies a flat item shape. Layer zero uses Minecraft's
   existing green kelp texture as a placeholder. No image needs copying.
   [en_us.json](../src/main/resources/assets/pokegarden/lang/en_us.json)
   gives the English display name. In the server's
   [recipe](../src/main/resources/data/pokegarden/recipe/leaf_cluster.json),
   `crafting_shapeless` means the two occupied squares can be anywhere.
   Each accepts any member of the leaves item tag. In 1.21.1 the folder
   is singular `recipe` and the result has `id` and `count`.
4. [pokegarden-species.txt](../src/main/resources/pokegarden-species.txt)
   is the one bundled filename stem and command word. In `ecology/`,
   `SpeciesRuleLoader.bundledName` reads the text from the mod and trims
   the newline. `ContentValidator` still checks the name against the
   [rule file](../src/main/resources/data/pokegarden/ecology/caterpie.json).
   Its existing `"species": "species:caterpie"` supplies the actor species.
   The adapter removes the ecology prefix for Cobblemon. We need no
   second species field or Java class for this species. Higher priority
   datapacks can still replace this rule file.
5. `SpeciesRules.mealTarget` follows the resident tree down to meal leaves.
   It uses the largest meal threshold for the display and to stop eating
   extra drops. The bundled file has one such leaf. The Phase 3 evaluator
   still decides whether the **whole** tree passes, including any groups.

## One update on the server

Open [GardenSimulation.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenSimulation.java).
Even single-player runs a server. A tick is one step on its clock.
`% 40` gives the remainder after dividing by 40. If it is nonzero, the
method returns immediately. At the usual 20 ticks per second we do the
work below about once every two seconds.

- Find the shared garden in the Overworld's storage, then its actual
  dimension. Return early if the center is inactive. This avoids scanning
  a distant garden on behalf of a player who has left.
- Scan once. Wait if the scan is partial. A log in an unloaded chunk could
  still belong to a tree, or the missing chunk could contain our actor.
- Read the current rules. An unreadable or invalid file pauses progress.
  A warning is limited to once a minute and inspection shows the error.
- Refresh the claim, read the previous progress, then call `advance`.
  A true return means one change happened and produces one transition log.
  Read the new progress to decide where the entity belongs. This order
  explains why eating meal three can take one more update to show residency.

### How can a loose item be reachable?

[GardenScanner.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenScanner.java)
keeps Phase 2's cylinder, meadow tag and connected-log count. Instead of
throwing away each sheltered log's address after counting it, `summarize`
stores its `BlockPos`. The size of that set is the branch count.

For movement we use one horizontal slice, the height of the player's feet
at definition. At each X and Z in the circle we require air at foot and
head height and a sturdy upward face on the block below. This deliberately
excludes tall grass, stairs that lack a sturdy top and changes of height.
We use loaded chunks only. `checkedChunks.add` returns true on the first
column in each chunk, so we check its entity loading and ticking once.

[GardenPaths.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenPaths.java)
takes that set of clear spots. It needs no running world.

1. At radius 16, the rim consists of spots more than 15 and at most 16
   blocks from the center. We compare squared distances to avoid square
   roots. Sorting X then Z gives us a repeatable choice starting west.
2. An entry path means a clear rim spot with one horizontal step onto
   clear ground at most 15 blocks from the center. Try other rim spots
   if needed. If all are isolated, a visitor can appear and wait.
3. From the chosen rim spot, put each clear neighbor in a queue. Take
   one out, look at its four neighbors and repeat. `seen.add` keeps us
   from going in circles. This is called **breadth-first search**.
   A gap, wall or diagonal-only connection stops this search.
4. An `AABB` is a box around the area. The scanner asks for live
   `ItemEntity` objects in that box. Pressing Q makes one. The item must
   be on the ground, be the registered Leaf Cluster and stand on a spot
   in the reachable set. This last test also excludes the box's corners.
   A stack of three is one entity with a count of three.
5. `Scan.snapshot` turns live objects into numbers and yes/no answers.
   It adds the stack counts, counts saved meal IDs, checks the claimed
   log is still sheltered and reports whether there is an entrance.
   A partial scan leaves visit facts unknown. The evaluator sees only
   values. It cannot move an entity, spend an item or award a claim.

## Who may change state?

Read the files in [pokemon/](../src/main/java/dev/ghstnte/pokegarden/pokemon)
together. `LifecycleState.java` lists the four possible states. An **enum**
is a fixed set of named choices. A **state machine** uses the current
choice to decide what can happen next.

[LifecycleCoordinator.java](../src/main/java/dev/ghstnte/pokegarden/pokemon/LifecycleCoordinator.java)
owns that choice. `Progress` is a record you can read without permission
to edit the coordinator. `Set.copyOf` also protects the meal history.
A UUID is a long identifier. One identifies the individual, another the
current visit, and a fresh one identifies each actual meal.

| Before the switch | What the chosen case does |
| --- | --- |
| ABSENT | Require an available rim plus passing appearance rules. Allocate an actor ID and enter APPEARING. |
| APPEARING | Withdraw if the habitat fails or all rim space disappears on a complete scan. Otherwise require appearance and the visit tree. Give the same actor a visit ID and a fresh counter. |
| VISITOR | Check that the reported meals and claim agree with our records. Ask the evaluator about residency. For this file both three meals and a claimed branch must pass. |
| RESIDENT | Do nothing to the state. Later scans cannot repeat the promotion. |

Only one arrow case runs. The final comparison with `before` guards the
change notification. `Runnable changed` is a small job with no arguments.
The manager passes `this::setDirty` to tell Minecraft there is work for
the next save. This also lets tests supply a job that counts changes.

[BranchClaims.java](../src/main/java/dev/ghstnte/pokegarden/pokemon/BranchClaims.java)
is a map from log position to actor ID. `putIfAbsent` gives a free log
to the caller and leaves an existing owner in place. Asking for your own
log twice succeeds. Another actor has to wait. `updateClaim` keeps a
valid claim or releases it and tries the remaining candidates in sorted
order. Only visitors and residents claim. Removing the actor, moving the
garden or losing shelter releases ownership. A missing entity alone
does not end the actor's membership. A resident keeps its status even
if the log is later removed.

## Follow one bite

Return to `GardenSimulation`. The adapter gives back a Minecraft `Mob`.
An appearance waits with AI disabled. On entry the server moves it one
step inside and enables AI. If it leaves the walking area we return it
to a clear spot. A resident rests on clear ground nearest its branch,
or near the center if there is no longer a branch.

1. Pick the nearest reachable drop. Beyond 1.5 blocks we set a
   `WalkTarget` in the mob's brain and ask its navigator to walk there.
   The brain stores intentions and navigation works out the steps.
   Minecraft handles those steps between garden updates.
2. Once close enough, check that the item still exists, stop walking
   and clear the target. Copy the stack and subtract one. Discard an
   empty drop or put the smaller stack back so clients see the change.
3. Only now publish `ItemConsumed`, our `item_consumed` message.
   [VisitEvents.java](../src/main/java/dev/ghstnte/pokegarden/pokemon/VisitEvents.java)
   is a small **event bus**. It holds a list of functions. `subscribe`
   adds one and `publish` calls each with the same message immediately.
   The event carries event ID, eater ID, visit ID and registered item ID.
4. The coordinator's listener accepts meals only in VISITOR.
   [CounterService.java](../src/main/java/dev/ghstnte/pokegarden/pokemon/CounterService.java)
   represents a single counter. Its event type fixes the kind to
   `item_consumed`, its scope is `current_visit`, and the constructor
   binds actor and item. `startVisit` clears the set only when the ID
   changes. A late message from yesterday's visit fails the ID check.
5. Java's `&&` stops at the first false condition. A stranger's meal
   cannot even reserve an event ID. A set accepts an ID only once.
   This is **deduplication**. Its size is the count, so we cannot save
   a count of three alongside only two accepted IDs. The listener marks
   the world dirty only after a successful addition.

## Two kinds of persistence

[GardenManager.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenManager.java)
extends the Phase 2 `SavedData` in `data/pokegarden.dat`. That file is
the authority for the whole shared garden. `GardenVersion` is our format
number. The old file has no such field, reads as version zero and starts
without an actor. Version one adds the following values. The reader
rejects a newer format it cannot understand.

| Saved fields | What the reader restores |
| --- | --- |
| Species, Actor, State | Species ID, stable actor UUID and enum name. No Actor means ABSENT. |
| Visit, Meals | The visit UUID and a list of UUIDs. Minecraft stores each UUID as an array of integers. Rebuilding the set restores both the count and duplicate protection. |
| Branch | The packed position of the log owned by Actor. No Branch means no claim. |
| Pokemon | A copy of the initial Cobblemon individual in NBT, Minecraft's named binary data format, for rebuilding a missing view. |

The live Pokémon entity is the visible part. Its chunk normally saves
it separately. [ActorPolicy.java](../src/main/java/dev/ghstnte/pokegarden/pokemon/ActorPolicy.java)
makes the decisions without a server. Keep a matching tagged entity,
restore a missing one, remove an obsolete tagged view, and leave an
unmarked entity alone even if its UUID conflicts.

[CobblemonAdapter.java](../src/main/java/dev/ghstnte/pokegarden/integration/CobblemonAdapter.java)
contains all calls into Cobblemon. Fabric's entity-load callback queues
only Pokémon with the `pokegarden_managed` entity tag. At the end of the
tick the adapter drops stale IDs and wrong dimensions, after Minecraft
has finished adding entities. Each complete garden update also looks up
the canonical UUID. Normal world loads reuse the existing individual.
For a missing view we create the named species, restore the backup if
available, assign the same UUID to the Pokémon and Minecraft entity,
tag it, enable persistence, position it and check the result of adding it.
Minecraft's entity UUID also prevents two accepted live copies with that
ID in the same level. A rejected add can be retried next update.

[GardenCommands.java](../src/main/java/dev/ghstnte/pokegarden/garden/GardenCommands.java)
also removes a loaded old view when redefining across dimensions.
Plain inspection shows counts. Species inspection and debug share
one read-only report including IDs, live position, meals, claim, edge,
and every Phase 3 requirement. A failed visit line after the food is
gone tells you what would be missing for entry **now**. It does not
undo an existing visit.

## What the tests can tell us

Run `./gradlew test build` with JDK 21. Open
`build/reports/tests/test/index.html`. The [test folder](../src/test/java/dev/ghstnte/pokegarden)
contains these checks alongside the earlier tests.

- `pokemon/LifecycleCoordinatorTest.java` runs the bundled rules through
  an appearance, a withdrawal and a complete visit. It sends duplicate,
  wrong-actor, wrong-item and stale events, tries a false snapshot and
  checks resets, exclusive claims and exactly one promotion.
- `pokemon/ActorPolicyTest.java` tries missing, matching, stale and
  unmarked entities and the capture decision using just UUIDs and tags.
- `garden/GardenPathsTest.java` builds tiny maps by hand. Trace the
  queue to see why the diagonal spot stays outside. `GardenScannerTest`
  now checks actual branch positions.
- `garden/GardenManagerTest.java` writes a visitor and a sample backup to
  a temporary folder. It reopens the data, repeats a meal, adds the last
  meal and reloads the resident. This exercises real Minecraft storage.
- `PokeGardenModTest.java` checks entrypoint names, listener registration,
  recipe, translation and model, and scans Java for a species name or
  misplaced Cobblemon import. Minecraft opens its writable registry in
  the game, so JUnit does not run the item entrypoint.

This phase supports one shared garden, one actor, one food and one flat
walking layer. A walkable map is a simple prediction. Mobs, other AI,
hazards or a changing world can interfere with real movement. Players
can pick up or lose dropped items as usual. The backup preserves the
initial individual if it disappears. Later changes outside the garden
system rely on the normal chunk save. Battle rules and third-party catch
mechanisms are outside this loop. No client was launched for these checks.
Use the checklist for rendering, crafting, movement, actual throws,
chunk unloading and full game restart behavior.

## Reproduce the API checks

I used JDK 21, Minecraft 1.21.1 with Mojang official mappings, Fabric
Loader 0.20.1, Fabric API 0.116.6+1.21.1, Loom 1.17.21 and Cobblemon
1.8.4F (`com.cobblemon:fabric:1.8.4+1.21.1`). No dependencies changed.
The Gradle download contains the classes directly. I compared the mapped
paths with Gradle's `sourceSets.main.compileClasspath`. The mapped file
stems here were `fabric-37f46004` and `minecraft-merged-a2536767bd`.
The hashes can vary. Use Bash from the project after the build.

```sh
export JAVA_HOME="$HOME/jdks/jdk-21"
export PATH="$JAVA_HOME/bin:$PATH"
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
find "$cache" -type f -name '*1.8.4*1.21.1*.jar'
raw=$(find "$cache/modules-2" -name 'fabric-1.8.4+1.21.1.jar' -print -quit)
cob=$(find .gradle/loom-cache -path '*/com/cobblemon/*' -name '*1.8.4+1.21.1.jar' -print -quit)
mc=$(find .gradle/loom-cache -name 'minecraft-merged-*-1.21.1-*.jar' ! -name '*-sources.jar' -print -quit)
fab=$(find .gradle/loom-cache -name 'fabric-*.jar' ! -name '*sources*' | paste -sd:)
jar tf "$raw" | grep -E 'PokemonEntity.class|CobblemonEvents.class'
jar tf "$cob" | grep -E 'PokemonProperties|Despawner|HitEvent|PokemonEntity.*Event|Caterpie|caterpie.json'
jar tf "$mc" | grep -E 'ServerLevel.class|tags/item/leaves.json|textures/item/kelp.png'
base=com.cobblemon.mod.common
javap -classpath "$cob" "$base".api.events.{CobblemonEvents,Cancelable}
javap -classpath "$cob" "$base".api.events.entity.{PokemonEntity{Load,Save,SaveToWorld}Event,SpawnEvent}
javap -classpath "$cob" "$base".api.events.{pokeball.{PokeBallCaptureCalculatedEvent,ThrownPokeballHitEvent},pokemon.PokemonCapturedEvent}
javap -classpath "$cob" "$base".api.{reactive.{Observable,CancelableObservable},entity.Despawner}
javap -classpath "$cob" "$base".{pokemon.Species,entity.ai.OmniPathNavigation}
javap -classpath "$cob" -p -c "$base".api.pokemon.{PokemonProperties,PokemonProperties\$Companion}
javap -classpath "$cob" -p -c "$base".pokemon.Pokemon
javap -classpath "$cob" -p -c "$base".entity.pokemon.{PokemonEntity,PokemonServerDelegate,CobblemonAgingDespawner}
javap -classpath "$cob" -p -c "$base".entity.{pokeball.EmptyPokeBallEntity,ai.FollowWalkTargetTask}
```

`javap` shows compiled methods. `-p` includes private helpers and `-c`
shows the instructions. Search for a method name to find what it calls.
The lists below shorten package names. Read the types inside parentheses
from left to right, then read the result after the arrow. `void` means
there is no return value.

### Create, save and remove

```text
PokemonProperties.Companion → static PokemonProperties.Companion
PokemonProperties.Companion.parse(String) → PokemonProperties
PokemonProperties.Companion.parse(String, String) → PokemonProperties
PokemonProperties.Companion.parse(String, String, String) → PokemonProperties
PokemonProperties.createEntity(Level) → PokemonEntity
PokemonProperties.createEntity(Level, ServerPlayer) → PokemonEntity
Pokemon.sendOut(ServerLevel, Vec3, IllusionEffect, Function1<? super PokemonEntity, Unit>) → PokemonEntity
Pokemon()
Pokemon.getUuid() → UUID
Pokemon.setUuid(UUID) → void
Pokemon.getSpecies() → Species
Species.getName() → String
Pokemon.getPersistentData() → CompoundTag
Pokemon.onChange(PokemonUpdatePacket<?>) → void
Pokemon.saveToNBT(RegistryAccess, CompoundTag) → CompoundTag
Pokemon.loadFromNBT(RegistryAccess, CompoundTag) → Pokemon
PokemonEntity.getPokemon() → Pokemon
PokemonEntity.setPokemon(Pokemon) → void
PokemonEntity.getNavigation() → OmniPathNavigation
PokemonEntity.remove(Entity.RemovalReason) → void
PokemonEntity.saveWithoutId(CompoundTag) → CompoundTag
PokemonEntity.load(CompoundTag) → void
PokemonEntity.shouldBeSaved() → boolean
PokemonEntity.checkDespawn() → void
PokemonEntity.isPersistenceRequired() → boolean
PokemonEntity.getDespawner() → Despawner<PokemonEntity>
PokemonEntity.setDespawner(Despawner<PokemonEntity>) → void
PokemonEntity.getQueuedToDespawn() → boolean
PokemonEntity.setQueuedToDespawn(boolean) → void
Despawner<T>.beginTracking(T) → void
Despawner<T>.shouldDespawn(T) → boolean
CobblemonAgingDespawner<T>.shouldDespawn(T) → boolean
```

- `Companion` is the object Kotlin exposes to Java for parsing. The
  one-argument creation overload builds the entity without a player.
  This leaves time to tag and position it before `addFreshEntity`.
  We do not need the send-out effects or Kotlin callback.
- The persistent data getter returns a mutable tag. The Java change
  method takes a packet argument. Its instructions return immediately
  without store coordinates. With a store, it optionally sends a packet
  and tells the store the Pokémon changed. There is no Java zero-argument
  overload here. We use Minecraft's saved entity tag for recognition
  and the garden's `setDirty()` for progress. Neither depends on a wild
  individual being in a player's storage.
- `checkDespawn` asks the despawner only for an ownerless Pokémon whose
  persistence check is false. The override first checks the inherited
  flag. `Mob.setPersistenceRequired()` sets that flag, so a managed
  actor skips the normal age and distance decision. The default aging
  check spares young, busy or riding Pokémon and those near players.
  Otherwise age and nearest-player distance determine removal. A
  separately queued discard, death or operator removal can still happen.
- `shouldBeSaved` excludes owned and NPC-owned cases. For our wild
  entity, persistence can qualify it even with ordinary wild saving off.
  The save-to-world event can then veto saving. Changing this event
  would affect disk storage, not the age check. We leave it alone.

### Which event actually stops a ball?

These are public static final fields on `CobblemonEvents`. The type
inside angle brackets is what the listener receives.

```text
POKEMON_ENTITY_SAVE_TO_WORLD  CancelableObservable<PokemonEntitySaveToWorldEvent>
POKEMON_ENTITY_LOAD           CancelableObservable<PokemonEntityLoadEvent>
POKEMON_ENTITY_SAVE           EventObservable<PokemonEntitySaveEvent>
ENTITY_SPAWN                  CancelableObservable<SpawnEvent<?>>
THROWN_POKEBALL_HIT           CancelableObservable<ThrownPokeballHitEvent>
POKE_BALL_CAPTURE_CALCULATED  EventObservable<PokeBallCaptureCalculatedEvent>
POKEMON_CAPTURED              EventObservable<PokemonCapturedEvent>

Observable<T>.subscribe(Consumer<T>) → ObservableSubscription<T>
Consumer<T>.accept(T) → void
Cancelable.cancel() → void
Cancelable.isCanceled() → boolean
PokemonEntitySaveToWorldEvent.getPokemonEntity() → PokemonEntity
PokemonEntityLoadEvent.getPokemonEntity() → PokemonEntity
PokemonEntityLoadEvent.getNbt() → CompoundTag
PokemonEntitySaveEvent.getPokemonEntity() → PokemonEntity
PokemonEntitySaveEvent.getNbt() → CompoundTag
SpawnEvent<T>.getEntity() → T
ThrownPokeballHitEvent.getPokemon() → PokemonEntity
ThrownPokeballHitEvent.getPokeBall() → EmptyPokeBallEntity
PokeBallCaptureCalculatedEvent.getPokemonEntity() → PokemonEntity
PokeBallCaptureCalculatedEvent.getCaptureResult() → CaptureContext
PokeBallCaptureCalculatedEvent.setCaptureResult(CaptureContext) → void
PokemonCapturedEvent.getPokemon() → Pokemon
PokemonCapturedEvent.getPlayer() → ServerPlayer
PokemonCapturedEvent.getPokeBallEntity() → EmptyPokeBallEntity
```

The load event can discard a loading entity. The save notification has
no cancel method. The spawn event concerns spawning. None of those
events vetoes a despawn or a throw. The calculated result is replaceable,
but the event has no cancel method. The captured event reports success
afterwards. In `EmptyPokeBallEntity.onHitEntity` the canceled hit branch
completes the capture future with false, calls `drop()` and returns before
`attemptCatch`. This is why the adapter cancels **THROWN_POKEBALL_HIT**
for tagged actors, including appearances. It does nothing to any other
throw and still logs successful ordinary catches.

### Minecraft and Fabric

```sh
javap -classpath "$mc" -c net.minecraft.{server.level.ServerLevel,world.entity.Mob}
javap -classpath "$mc" net.minecraft.server.{MinecraftServer,level.{ServerPlayer,ServerChunkCache}}
javap -classpath "$mc" net.minecraft.world.entity.{Entity,LivingEntity,item.ItemEntity,ai.navigation.PathNavigation}
javap -classpath "$mc" net.minecraft.world.entity.ai.{Brain,memory.MemoryModuleType,memory.WalkTarget}
javap -classpath "$mc" net.minecraft.world.level.{ChunkPos,Level,EntityGetter,chunk.LevelChunk,block.state.BlockBehaviour\$BlockStateBase}
javap -classpath "$mc" net.minecraft.world.phys.{AABB,Vec3}
javap -classpath "$mc" net.minecraft.world.item.{Item,Item\$Properties,ItemStack,CreativeModeTabs,CreativeModeTab\$Output}
javap -classpath "$mc" net.minecraft.core.{Registry,registries.BuiltInRegistries,BlockPos,Vec3i,SectionPos,Direction}
javap -classpath "$mc" net.minecraft.nbt.{CompoundTag,CollectionTag,ListTag,Tag,NbtUtils}
javap -classpath "$mc" net.minecraft.world.level.{saveddata.SavedData,saveddata.SavedData\$Factory,storage.DimensionDataStorage}
javap -classpath "$mc" net.minecraft.{resources.ResourceLocation,server.packs.resources.ResourceProvider,commands.Commands,commands.CommandSourceStack,network.chat.Component}
javap -classpath "$fab" net.fabricmc.fabric.api.event.Event
javap -classpath "$fab" net.fabricmc.fabric.api.event.lifecycle.v1.{ServerTickEvents,ServerTickEvents\$EndTick,ServerEntityEvents,ServerEntityEvents\$Load}
javap -classpath "$fab" net.fabricmc.fabric.api.itemgroup.v1.{ItemGroupEvents,ItemGroupEvents\$ModifyEntries,FabricItemGroupEntries}
```

The earlier [command and storage signatures](phase-2-walkthrough.md)
and [rule-loading signatures](phase-3-walkthrough.md) still apply.
These are the calls and fields to follow for the new work. Some come
from a parent class or interface.

```text
Event<T>.register(T) → void
ServerTickEvents.END_SERVER_TICK → Event<EndTick>
EndTick.onEndTick(MinecraftServer) → void
ServerEntityEvents.ENTITY_LOAD → Event<Load>
Load.onLoad(Entity, ServerLevel) → void
MinecraftServer.getTickCount() → int
MinecraftServer.getLevel(ResourceKey<Level>) → ServerLevel
MinecraftServer.getResourceManager() → ResourceManager
Level.dimension() → ResourceKey<Level>
Level.registryAccess() → RegistryAccess
ServerLevel.addFreshEntity(Entity) → boolean
ServerLevel.getEntity(UUID) → Entity
ServerLevel.areEntitiesLoaded(long) → boolean
ServerLevel.isPositionEntityTicking(BlockPos) → boolean
ChunkPos.asLong(BlockPos) → long
LevelChunk.getBlockState(BlockPos) → BlockState
BlockBehaviour.BlockStateBase.isAir() → boolean
BlockBehaviour.BlockStateBase.isFaceSturdy(BlockGetter, BlockPos, Direction) → boolean
BlockPos(int, int, int)
BlockPos.immutable(), above(), below(), relative(Direction), offset(int, int, int) → BlockPos
Vec3i.distSqr(Vec3i) → double
Vec3i.compareTo(Vec3i) → int
Direction.UP, NORTH, SOUTH, EAST, WEST → Direction
AABB(BlockPos)
AABB.inflate(double, double, double) → AABB
EntityGetter.getEntitiesOfClass(Class<T>, AABB, Predicate<? super T>) → List<T>
Entity.level() → Level
Entity.blockPosition() → BlockPos
Entity.getX(), getY(), getZ(), distanceToSqr(Entity) → double
Entity.isAlive(), onGround(), isRemoved() → boolean
Entity.getUUID() → UUID
Entity.setUUID(UUID) → void
Entity.getTags() → Set<String>
Entity.addTag(String) → boolean
Entity.moveTo(Vec3), teleportTo(double, double, double), discard() → void
Vec3.atBottomCenterOf(Vec3i) → Vec3
Mob.setPersistenceRequired(), setNoAi(boolean) → void
Mob.isPersistenceRequired() → boolean
Mob.getNavigation() → PathNavigation
PathNavigation.moveTo(double, double, double, double) → boolean
PathNavigation.stop() → void
LivingEntity.getBrain() → Brain<?>
MemoryModuleType.WALK_TARGET → MemoryModuleType<WalkTarget>
WalkTarget(BlockPos, float, int)
Brain.setMemory(MemoryModuleType<U>, U), eraseMemory(MemoryModuleType<U>) → void
ItemEntity.getItem() → ItemStack
ItemEntity.setItem(ItemStack) → void
ItemStack.getCount() → int
ItemStack.is(Item), isEmpty() → boolean
ItemStack.copy() → ItemStack
ItemStack.shrink(int) → void
Item.Properties()
Item(Item.Properties)
BuiltInRegistries.ITEM → DefaultedRegistry<Item>
ResourceLocation.parse(String) → ResourceLocation
Registry.register(Registry<V>, ResourceLocation, T) → T where T extends V
CreativeModeTabs.INGREDIENTS → ResourceKey<CreativeModeTab>
ItemGroupEvents.modifyEntriesEvent(ResourceKey<CreativeModeTab>) → Event<ModifyEntries>
ModifyEntries.modifyEntries(FabricItemGroupEntries) → void
CreativeModeTab.Output.accept(ItemLike) → void
SavedData.setDirty() → void
CompoundTag()
CompoundTag.isEmpty(), contains(String), hasUUID(String) → boolean
CompoundTag.putUUID(String, UUID), putString(String, String), putLong(String, long), putInt(String, int) → void
CompoundTag.getUUID(String) → UUID
CompoundTag.getString(String) → String
CompoundTag.getInt(String) → int
CompoundTag.getLong(String) → long
CompoundTag.put(String, Tag) → Tag
CompoundTag.copy(), getCompound(String) → CompoundTag
CompoundTag.getList(String, int) → ListTag
ListTag() extends CollectionTag<Tag>, a Java AbstractList<Tag>
ListTag.add(Tag) → boolean
Tag.TAG_INT_ARRAY → byte
NbtUtils.createUUID(UUID) → IntArrayTag
NbtUtils.loadUUID(Tag) → UUID
```

Cobblemon's `OmniPathNavigation` extends Minecraft's ground navigator.
Its `FollowWalkTargetTask` reads `WALK_TARGET` and accepts an ordinary
Minecraft `WalkTarget`. We can use the standard Minecraft methods on
the returned mob and keep every Cobblemon import inside the adapter.
